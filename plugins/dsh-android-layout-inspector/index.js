/**
 * Android Layout Inspector bundle — Host half.
 *
 * Serves the panel's device/snapshot APIs over the Harness web server and keeps
 * captured PNGs in a short in-memory cache so the browser can render them with
 * a normal `<img>` request. Every route passes through the Host connection
 * trust fence before touching ADB.
 */
import { randomUUID } from 'node:crypto'
import { execFile, spawn } from 'node:child_process'
import { captureBounds, captureLayout, captureSemantics, InspectorError, listDevices } from './lib/inspector.js'
import { createDeviceTool } from './lib/device-tool.js'

const PREFIX = '/api/android-layout-inspector'
/** Prefix routes are registered without a trailing slash; the web server adds it when matching. */
const SCREENSHOT_PATH = `${PREFIX}/screenshot`
const MAX_CAPTURES = 10
const CAPTURE_TTL_MS = 3 * 60 * 1_000
const CAPTURE_STORE = Symbol.for('dsh.android-layout-inspector.captures')

/** Keep screenshots across Host plugin reloads so an open panel's URL survives HMR. */
function captureStore() {
  const existing = globalThis[CAPTURE_STORE]
  if (existing instanceof Map) return existing
  const created = new Map()
  globalThis[CAPTURE_STORE] = created
  return created
}

export const inject = ['webServer', 'connection', 'tools', 'workingDirectory']

/** Read the row config with defaults, tolerating an absent row or schema. */
function readConfig(config) {
  return {
    adbPath: typeof config?.adbPath === 'string' ? config.adbPath.trim() : '',
    serial: typeof config?.serial === 'string' ? config.serial.trim() : '',
    timeoutMs: Number.isFinite(config?.commandTimeoutMs) ? config.commandTimeoutMs : 15_000,
  }
}

/** JSON response with live facts marked uncacheable. */
function sendJson(res, status, payload) {
  res.statusCode = status
  res.setHeader('content-type', 'application/json; charset=utf-8')
  res.setHeader('cache-control', 'no-store')
  res.setHeader('x-content-type-options', 'nosniff')
  res.end(JSON.stringify(payload))
}

/** 405 response naming the only supported method. */
function sendMethodNotAllowed(res, allow) {
  res.statusCode = 405
  res.setHeader('allow', allow)
  res.end()
}

/** Read a bounded JSON request body; undefined when it is absent or too large. */
async function readJsonBody(req, maxBytes = 16 * 1024) {
  const chunks = []
  let size = 0
  for await (const chunk of req) {
    size += chunk.byteLength
    if (size > maxBytes) return undefined
    chunks.push(chunk)
  }
  try {
    const value = JSON.parse(Buffer.concat(chunks).toString('utf8'))
    return typeof value === 'object' && value !== null ? value : undefined
  } catch {
    return undefined
  }
}

/** Run a short adb command and return its text output. */
function runAdbShort(adb, serial, args, timeoutMs = 6_000) {
  return new Promise((resolve, reject) => {
    execFile(
      adb.command,
      ['-s', serial, ...args],
      { encoding: 'utf8', timeout: timeoutMs, maxBuffer: 4 * 1024 * 1024, windowsHide: true },
      (error, stdout, stderr) => {
        if (error) {
          reject(new Error(String(stderr || stdout || error.message).trim().slice(0, 600)))
          return
        }
        resolve(String(stdout || '').trim())
      },
    )
  })
}

/** Stable wire shape for every failure the panel can explain. */
function failure(error) {
  if (error instanceof InspectorError) {
    return {
      code: error.code,
      message: error.message,
      ...(error.hint === undefined ? {} : { hint: error.hint }),
      ...(error.details === undefined ? {} : { details: error.details }),
    }
  }
  return {
    code: 'INTERNAL_ERROR',
    message: error instanceof Error ? error.message : String(error),
  }
}

/** Status for a structured capture failure. */
function statusOf(error) {
  if (!(error instanceof InspectorError)) return 502
  if (error.code === 'ADB_NOT_FOUND') return 503
  if (error.code === 'NO_DEVICE' || error.code === 'DEVICE_NOT_READY') return 409
  if (error.code === 'INVALID_REQUEST') return 400
  if (error.code === 'ADB_COMMAND_FAILED') return 502
  return 502
}

/** Drop captures past their TTL and keep only the newest few. */
function pruneCaptures(captures) {
  const now = Date.now()
  for (const [id, entry] of captures) {
    if (now - entry.createdAt > CAPTURE_TTL_MS) captures.delete(id)
  }
  while (captures.size > MAX_CAPTURES) {
    const oldest = captures.keys().next().value
    if (oldest === undefined) break
    captures.delete(oldest)
  }
}

/** Stream Android's H.264 screenrecord output to one browser connection. */
function streamLive(adb, serial, req, res) {
  const child = spawn(
    adb.command,
    ['-s', serial, 'exec-out', 'screenrecord', '--output-format=h264', '--bit-rate', '8000000', '--time-limit', '180', '-'],
    { windowsHide: true, stdio: ['ignore', 'pipe', 'pipe'] },
  )
  let started = false
  let stopped = false
  let failed = false
  let stderr = ''
  let timer

  const fail = (error) => {
    if (failed || res.writableEnded || res.destroyed) return
    failed = true
    if (started) {
      if (!res.writableEnded && !res.destroyed) res.end()
      return
    }
    if (timer !== undefined) clearTimeout(timer)
    sendJson(res, 502, {
      ok: false,
      error: {
        code: 'LIVE_FAILED',
        message: stderr.trim().slice(0, 500) || error?.message || 'screenrecord failed',
        hint: '设备可能不支持 screenrecord，或当前窗口禁止录屏。',
      },
    })
  }

  const start = () => {
    if (started) return
    started = true
    if (timer !== undefined) clearTimeout(timer)
    res.statusCode = 200
    res.setHeader('content-type', 'application/octet-stream')
    res.setHeader('cache-control', 'no-store')
    res.setHeader('x-content-type-options', 'nosniff')
    res.socket?.setNoDelay(true)
    res.flushHeaders?.()
  }

  timer = setTimeout(() => {
    if (!started) {
      child.kill()
      fail(new Error('screenrecord produced no video data'))
    }
  }, 8_000)

  child.stdout.on('data', (chunk) => {
    if (stopped) return
    start()
    if (!res.write(chunk)) child.stdout.pause()
  })
  child.stderr.on('data', (chunk) => {
    stderr = `${stderr}${chunk.toString('utf8')}`.slice(-2_000)
  })
  child.on('error', (error) => fail(error))
  child.on('close', (code) => {
    if (timer !== undefined) clearTimeout(timer)
    if (!started) {
      fail(new Error(stderr.trim() || `screenrecord exited with code ${String(code)}`))
      return
    }
    if (!res.writableEnded && !res.destroyed) res.end()
  })
  res.on('drain', () => {
    if (!stopped) child.stdout.resume()
  })
  const stop = () => {
    if (stopped) return
    stopped = true
    if (timer !== undefined) clearTimeout(timer)
    if (!child.killed) child.kill()
    if (!res.writableEnded && !res.destroyed) res.end()
  }
  req.on('aborted', stop)
  res.on('close', stop)
  return stop
}

/** Register the device, snapshot, and screenshot routes. */
export function apply(ctx, config) {
  const resolvedConfig = readConfig(config)
  /** captureId → { buffer, createdAt }; process-scoped so reloads keep open URLs valid. */
  const captures = captureStore()

  ctx.effect(
    () => ctx.tools.register(createDeviceTool(ctx, resolvedConfig)),
    'android-layout-inspector: android_device tool',
  )

  /** Apply the Host connection's Host/Origin and login-token fence. */
  const rejected = (req, res) => {
    const rejection = ctx.connection.requestRejection(req)
    if (rejection === undefined) return false
    res.statusCode = rejection
    res.end()
    return true
  }

  /** Resolve one online device, preferring the requested serial. */
  const resolveDevice = async (requested) => {
    const listing = await listDevices({
      adbPath: resolvedConfig.adbPath,
      serial: requested,
      timeoutMs: resolvedConfig.timeoutMs,
    })
    if (!listing.adb.available) {
      throw new InspectorError('ADB_NOT_FOUND', listing.adb.error?.message ?? '未找到 adb。', {
        hint: listing.adb.error?.hint,
        details: listing.adb.error?.details,
      })
    }
    const device =
      listing.devices.find((candidate) => candidate.serial === requested) ??
      listing.devices.find((candidate) => candidate.serial === listing.selected) ??
      listing.devices.find((candidate) => candidate.online)
    if (device === undefined) {
      throw new InspectorError('NO_DEVICE', '没有已连接的 Android 设备。', {
        hint: '请使用 USB 或无线调试连接设备，并在设备上允许 USB 调试。',
      })
    }
    if (!device.online) {
      throw new InspectorError(
        'DEVICE_NOT_READY',
        device.state === 'unauthorized' ? '设备尚未授权调试。' : `设备当前状态为 ${device.state}。`,
        {
          hint:
            device.state === 'unauthorized'
              ? '请解锁设备并点按“允许 USB 调试”。'
              : '请重新连接设备或重启 adb server 后重试。',
        },
      )
    }
    return {
      listing,
      device,
      adb: { command: listing.adb.path, source: listing.adb.source },
    }
  }

  /** Keep one interactive adb shell per device so taps do not spawn a new adb process. */
  const inputSessions = new Map()
  let cachedDevice
  const inputSession = (adb, serial) => {
    const current = inputSessions.get(serial)
    if (current && current.child.exitCode === null && !current.child.killed) {
      current.lastUsed = Date.now()
      if (current.timer !== undefined) clearTimeout(current.timer)
      current.timer = setTimeout(() => closeInputSession(serial), 60_000)
      return current
    }
    const child = spawn(adb.command, ['-s', serial, 'shell'], {
      windowsHide: true,
      stdio: ['pipe', 'ignore', 'ignore'],
    })
    child.on('exit', () => {
      if (inputSessions.get(serial)?.child === child) inputSessions.delete(serial)
    })
    child.on('error', () => {
      if (inputSessions.get(serial)?.child === child) inputSessions.delete(serial)
    })
    child.stdin?.on('error', () => {
      if (inputSessions.get(serial)?.child === child) inputSessions.delete(serial)
    })
    const session = {
      child,
      lastUsed: Date.now(),
      timer: setTimeout(() => closeInputSession(serial), 60_000),
    }
    inputSessions.set(serial, session)
    return session
  }
  const closeInputSession = (serial) => {
    const session = inputSessions.get(serial)
    if (session === undefined) return
    inputSessions.delete(serial)
    if (session.timer !== undefined) clearTimeout(session.timer)
    if (!session.child.killed) session.child.kill()
  }
  const writeInput = (adb, serial, line) => {
    const session = inputSession(adb, serial)
    if (!session.child.stdin) throw new Error('device input shell is unavailable')
    try {
      session.child.stdin.write(`${line}\n`)
    } catch (error) {
      closeInputSession(serial)
      throw error
    }
  }
  const resolveDeviceCached = async (requested) => {
    const now = Date.now()
    if (
      cachedDevice !== undefined
      && now - cachedDevice.at < 60_000
      && (requested.length === 0 || cachedDevice.device.serial === requested)
    ) {
      return cachedDevice
    }
    const resolved = await resolveDevice(requested)
    cachedDevice = { ...resolved, at: now }
    return cachedDevice
  }
  ctx.effect(() => () => {
    for (const serial of [...inputSessions.keys()]) closeInputSession(serial)
  }, 'android-layout-inspector: input shells')

  ctx.effect(
    () => ctx.webServer.register({
      kind: 'exact',
      path: `${PREFIX}/devices`,
      handler: async (req, res) => {
        if (rejected(req, res)) return
        if (req.method !== 'GET') {
          sendMethodNotAllowed(res, 'GET')
          return
        }
        try {
          const listing = await listDevices({
            adbPath: resolvedConfig.adbPath,
            serial: resolvedConfig.serial,
            timeoutMs: resolvedConfig.timeoutMs,
          })
          sendJson(res, 200, {
            ok: true,
            adb: listing.adb,
            devices: listing.devices,
            selected: listing.selected,
          })
        } catch (error) {
          sendJson(res, statusOf(error), { ok: false, error: failure(error) })
        }
      },
    }),
    `android-layout-inspector: GET ${PREFIX}/devices`,
  )

  ctx.effect(
    () => ctx.webServer.register({
      kind: 'exact',
      path: `${PREFIX}/snapshot`,
      handler: async (req, res) => {
        if (rejected(req, res)) return
        if (req.method !== 'GET') {
          sendMethodNotAllowed(res, 'GET')
          return
        }
        try {
          const url = new URL(req.url ?? '/', 'http://localhost')
          const requested = (url.searchParams.get('serial') ?? '').trim()
          if (requested.length > 256 || /[\u0000-\u001f]/.test(requested)) {
            throw new InspectorError('INVALID_REQUEST', '设备序列号不合法。', {
              hint: '请从设备列表重新选择设备。',
            })
          }
          const { listing, device, adb } = await resolveDevice(requested)
          const capture = await captureLayout(adb, device.serial, {
            timeoutMs: resolvedConfig.timeoutMs,
            includeSemantics: false,
          })

          let screenshotUrl = null
          if (capture.screenshot.buffer !== null) {
            const captureId = randomUUID()
            captures.set(captureId, {
              buffer: capture.screenshot.buffer,
              createdAt: Date.now(),
            })
            pruneCaptures(captures)
            screenshotUrl = `${SCREENSHOT_PATH}/${captureId}.png`
          }

          const { screenshot: _screenshot, ...payload } = capture
          sendJson(res, 200, {
            ok: true,
            ...payload,
            screenshotUrl,
            device: {
              ...payload.device,
              label: device.label,
              model: payload.device.model ?? device.model,
              state: device.state,
            },
            adb: {
              path: listing.adb.path,
              source: listing.adb.source,
            },
          })
        } catch (error) {
          sendJson(res, statusOf(error), { ok: false, error: failure(error) })
        }
      },
    }),
    `android-layout-inspector: GET ${PREFIX}/snapshot`,
  )

  ctx.effect(
    () => ctx.webServer.register({
      kind: 'exact',
      path: `${PREFIX}/bounds`,
      handler: async (req, res) => {
        if (rejected(req, res)) return
        if (req.method !== 'GET') {
          sendMethodNotAllowed(res, 'GET')
          return
        }
        try {
          const url = new URL(req.url ?? '/', 'http://localhost')
          const requested = (url.searchParams.get('serial') ?? '').trim()
          if (requested.length > 256 || /[\u0000-\u001f]/.test(requested)) {
            throw new InspectorError('INVALID_REQUEST', '设备序列号不合法。')
          }
          const { adb, device } = await resolveDevice(requested)
          const capture = await captureBounds(adb, device.serial, {
            timeoutMs: Math.max(resolvedConfig.timeoutMs, 12_000),
          })
          sendJson(res, 200, { ok: true, ...capture })
        } catch (error) {
          sendJson(res, statusOf(error), { ok: false, error: failure(error) })
        }
      },
    }),
    `android-layout-inspector: GET ${PREFIX}/bounds`,
  )

  ctx.effect(
    () => ctx.webServer.register({
      kind: 'exact',
      path: `${PREFIX}/input`,
      handler: async (req, res) => {
        if (rejected(req, res)) return
        if (req.method !== 'POST') {
          sendMethodNotAllowed(res, 'POST')
          return
        }
        try {
          const url = new URL(req.url ?? '/', 'http://localhost')
          const requested = (url.searchParams.get('serial') ?? '').trim()
          if (requested.length > 256 || /[\u0000-\u001f]/.test(requested)) {
            throw new InspectorError('INVALID_REQUEST', '设备序列号不合法。')
          }
          const body = await readJsonBody(req)
          if (body === undefined) throw new InspectorError('INVALID_REQUEST', '请求内容不合法。')
          const number = (value, name) => {
            const parsed = Number(value)
            if (!Number.isFinite(parsed) || parsed < 0 || parsed > 20_000) {
              throw new InspectorError('INVALID_REQUEST', `${name} 不合法。`)
            }
            return Math.round(parsed)
          }
          const { adb, device } = await resolveDeviceCached(requested)
          if (body.action === 'tap') {
            const x = number(body.x, 'x')
            const y = number(body.y, 'y')
            try {
              writeInput(adb, device.serial, `input tap ${x} ${y}`)
            } catch {
              await runAdbShort(adb, device.serial, ['shell', 'input', 'tap', String(x), String(y)])
            }
            sendJson(res, 200, { ok: true })
            return
          }
          if (body.action === 'swipe') {
            const x = number(body.x, 'x')
            const y = number(body.y, 'y')
            const x2 = number(body.x2, 'x2')
            const y2 = number(body.y2, 'y2')
            const duration = Math.max(50, Math.min(5_000, Number(body.duration) || 300))
            try {
              writeInput(adb, device.serial, `input swipe ${x} ${y} ${x2} ${y2} ${duration}`)
            } catch {
              await runAdbShort(adb, device.serial, ['shell', 'input', 'swipe', String(x), String(y), String(x2), String(y2), String(duration)])
            }
            sendJson(res, 200, { ok: true })
            return
          }
          if (body.action === 'key') {
            const key = String(body.key || '').toUpperCase()
            if (!/^[A-Z0-9_]+$/.test(key)) {
              throw new InspectorError('INVALID_REQUEST', '按键名称不合法。')
            }
            const event = key.startsWith('KEYCODE_') ? key : `KEYCODE_${key}`
            try {
              writeInput(adb, device.serial, `input keyevent ${event}`)
            } catch {
              await runAdbShort(adb, device.serial, ['shell', 'input', 'keyevent', event])
            }
            sendJson(res, 200, { ok: true })
            return
          }
          throw new InspectorError('INVALID_REQUEST', '不支持的输入动作。')
        } catch (error) {
          cachedDevice = undefined
          sendJson(res, statusOf(error), { ok: false, error: failure(error) })
        }
      },
    }),
    `android-layout-inspector: POST ${PREFIX}/input`,
  )

  ctx.effect(
    () => ctx.webServer.register({
      kind: 'exact',
      path: `${PREFIX}/semantics`,
      handler: async (req, res) => {
        if (rejected(req, res)) return
        if (req.method !== 'GET') {
          sendMethodNotAllowed(res, 'GET')
          return
        }
        try {
          const url = new URL(req.url ?? '/', 'http://localhost')
          const requested = (url.searchParams.get('serial') ?? '').trim()
          if (requested.length > 256 || /[\u0000-\u001f]/.test(requested)) {
            throw new InspectorError('INVALID_REQUEST', '设备序列号不合法。', {
              hint: '请从设备列表重新选择设备。',
            })
          }
          const { adb, device } = await resolveDevice(requested)
          const capture = await captureSemantics(adb, device.serial, {
            timeoutMs: Math.max(resolvedConfig.timeoutMs, 30_000),
          })
          sendJson(res, 200, { ok: true, ...capture })
        } catch (error) {
          sendJson(res, statusOf(error), { ok: false, error: failure(error) })
        }
      },
    }),
    `android-layout-inspector: GET ${PREFIX}/semantics`,
  )

  ctx.effect(
    () => ctx.webServer.register({
      kind: 'exact',
      path: `${PREFIX}/live`,
      handler: async (req, res) => {
        if (rejected(req, res)) return
        if (req.method !== 'GET') {
          sendMethodNotAllowed(res, 'GET')
          return
        }
        try {
          const url = new URL(req.url ?? '/', 'http://localhost')
          const requested = (url.searchParams.get('serial') ?? '').trim()
          if (requested.length > 256 || /[\u0000-\u001f]/.test(requested)) {
            throw new InspectorError('INVALID_REQUEST', '设备序列号不合法。', {
              hint: '请从设备列表重新选择设备。',
            })
          }
          const { adb, device } = await resolveDevice(requested)
          if (req.destroyed) return
          streamLive(adb, device.serial, req, res)
        } catch (error) {
          sendJson(res, statusOf(error), { ok: false, error: failure(error) })
        }
      },
    }),
    `android-layout-inspector: GET ${PREFIX}/live`,
  )

  ctx.effect(
    () => ctx.webServer.register({
      kind: 'prefix',
      path: SCREENSHOT_PATH,
      handler: (req, res) => {
        if (rejected(req, res)) return
        if (req.method !== 'GET' && req.method !== 'HEAD') {
          sendMethodNotAllowed(res, 'GET, HEAD')
          return
        }
        const pathname = new URL(req.url ?? '/', 'http://localhost').pathname
        const fileName = pathname.slice(SCREENSHOT_PATH.length + 1)
        const match = fileName.match(/^([0-9a-f-]{36})\.png$/)
        const entry = match === null ? undefined : captures.get(match[1])
        if (entry === undefined) {
          sendJson(res, 404, {
            ok: false,
            error: { code: 'SCREENSHOT_EXPIRED', message: '截图已过期，请刷新布局。' },
          })
          return
        }
        res.statusCode = 200
        res.setHeader('content-type', 'image/png')
        res.setHeader('content-length', String(entry.buffer.length))
        res.setHeader('cache-control', 'private, max-age=60')
        res.setHeader('x-content-type-options', 'nosniff')
        if (req.method === 'HEAD') {
          res.end()
          return
        }
        res.end(entry.buffer)
      },
    }),
    `android-layout-inspector: GET ${SCREENSHOT_PATH}/*`,
  )
}
