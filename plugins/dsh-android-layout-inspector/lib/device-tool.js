/**
 * Model-facing Android device tool. It exposes the same ADB surface the panel
 * uses, plus tap/swipe/key/text/launch/install, so an agent can close the loop:
 * edit workspace code, build/install with its normal shell tools, drive the app,
 * then capture a screenshot and read the hierarchy.
 */
import { execFile } from 'node:child_process'
import { mkdir, stat, writeFile } from 'node:fs/promises'
import { isAbsolute, join } from 'node:path'
import {
  captureLayout,
  captureSemantics,
  listDevices,
} from './inspector.js'

const ACTIONS = [
  'devices',
  'screenshot',
  'layout',
  'semantics',
  'tap',
  'swipe',
  'key',
  'text',
  'launch',
  'start',
  'install',
]

const DESCRIPTION = [
  'Control a connected Android device and inspect what is on screen.',
  'Use this after building/installing an app to launch it, drive it with tap/swipe/key/text, and verify with a screenshot or hierarchy.',
  'Screenshots are written under the current workspace in .dsh-device/; call read_image on the returned screenshotPath to look at one.',
  'Actions: devices, screenshot, layout, semantics, tap, swipe, key, text, launch, start, install.',
].join(' ')

const OUTPUT_SCHEMA = {
  type: 'object',
  properties: {
    ok: { type: 'boolean' },
    message: { type: 'string' },
    screenshotPath: { type: 'string' },
    serial: { type: 'string' },
    tree: { type: 'string' },
  },
  required: ['ok', 'message'],
  additionalProperties: true,
}

const PARAMETERS = {
  type: 'object',
  properties: {
    action: {
      type: 'string',
      enum: ACTIONS,
      description: 'Device operation to perform.',
    },
    serial: {
      type: 'string',
      description: 'Optional device serial. Defaults to the preferred/first online device.',
    },
    x: { type: 'number', description: 'Tap X coordinate, or swipe start X.' },
    y: { type: 'number', description: 'Tap Y coordinate, or swipe start Y.' },
    x2: { type: 'number', description: 'Swipe end X.' },
    y2: { type: 'number', description: 'Swipe end Y.' },
    duration: { type: 'number', description: 'Swipe duration in milliseconds (default 300).' },
    key: { type: 'string', description: 'Key event, such as BACK, HOME, ENTER, or KEYCODE_BACK.' },
    text: { type: 'string', description: 'Text to type into the focused field.' },
    package: { type: 'string', description: 'Application package for launch.' },
    component: { type: 'string', description: 'Activity component for start, for example com.example/.MainActivity.' },
    apk: { type: 'string', description: 'Absolute or workspace-relative APK path for install.' },
    maxNodes: { type: 'number', description: 'Maximum tree lines to return (default 180).' },
  },
  required: ['action'],
  additionalProperties: false,
}

/** Run one adb command without a shell. */
function runAdb(adb, serial, args, timeoutMs = 30_000) {
  return new Promise((resolve, reject) => {
    execFile(
      adb.command,
      ['-s', serial, ...args],
      { encoding: 'buffer', timeout: timeoutMs, maxBuffer: 16 * 1024 * 1024, windowsHide: true },
      (error, stdout, stderr) => {
        if (error) {
          const message = (Buffer.isBuffer(stderr) ? stderr.toString('utf8') : String(stderr ?? '')).trim()
            || (Buffer.isBuffer(stdout) ? stdout.toString('utf8') : String(stdout ?? '')).trim()
            || error.message
          reject(new Error(message.slice(0, 1_000)))
          return
        }
        resolve({
          stdout: Buffer.isBuffer(stdout) ? stdout.toString('utf8') : String(stdout ?? ''),
          stderr: Buffer.isBuffer(stderr) ? stderr.toString('utf8') : String(stderr ?? ''),
        })
      },
    )
  })
}

/** Resolve the requested online device through the panel's existing device API. */
async function resolveDevice(config, requested) {
  const listing = await listDevices({
    adbPath: config.adbPath,
    serial: requested || config.serial,
    timeoutMs: config.timeoutMs,
  })
  if (!listing.adb.available) {
    throw new Error(listing.adb.error?.message || 'adb is not available')
  }
  const device =
    listing.devices.find((candidate) => candidate.serial === requested) ??
    listing.devices.find((candidate) => candidate.serial === listing.selected) ??
    listing.devices.find((candidate) => candidate.online)
  if (device === undefined) throw new Error('no connected Android device')
  if (!device.online) throw new Error(`device ${device.serial} is ${device.state}`)
  return {
    adb: { command: listing.adb.path, source: listing.adb.source },
    device,
  }
}

/** Render a compact, model-readable tree. */
function formatTree(root, maxNodes) {
  if (!root) return '(no hierarchy)'
  const lines = []
  let truncated = false
  const walk = (node, depth) => {
    if (lines.length >= maxNodes) {
      truncated = true
      return
    }
    const visible = node.visible !== false
    if (visible) {
      const text = String(node.text || node.desc || '').replace(/\s+/g, ' ').trim()
      const id = node.resourceId ? ` id=${node.resourceId}` : ''
      const bounds = node.bounds
        ? ` [${node.bounds.left},${node.bounds.top}][${node.bounds.right},${node.bounds.bottom}]`
        : ''
      const flags = [
        node.clickable ? 'clickable' : '',
        node.scrollable ? 'scrollable' : '',
        node.focused ? 'focused' : '',
      ].filter(Boolean)
      lines.push(`${'  '.repeat(depth)}${node.shortClass || node.className}${id}${bounds}${flags.length > 0 ? ` (${flags.join(',')})` : ''}${text ? ` "${text.slice(0, 160)}"` : ''}`)
    }
    for (const child of node.children || []) walk(child, visible ? depth + 1 : depth)
  }
  walk(root, 0)
  if (truncated) lines.push(`… truncated at ${maxNodes} nodes`)
  return lines.join('\n')
}

/** Write one PNG under the session workspace and return its absolute path. */
async function saveScreenshot(cwd, serial, buffer) {
  const directory = join(cwd, '.dsh-device')
  await mkdir(directory, { recursive: true })
  const safeSerial = String(serial).replace(/[^A-Za-z0-9_.-]+/g, '_').slice(0, 40)
  const file = join(directory, `screen-${Date.now()}-${safeSerial}.png`)
  await writeFile(file, buffer)
  return file
}

/** Quote one string for the device's `/system/bin/sh`. */
function shellQuote(value) {
  return `'${String(value).replace(/'/g, `'\\''`)}'`
}

/** Validate a horizontal/vertical coordinate. */
function coordinate(value, name) {
  const number = Number(value)
  if (!Number.isFinite(number) || number < 0 || number > 20_000) {
    throw new Error(`${name} must be a coordinate between 0 and 20000`)
  }
  return Math.round(number)
}

/** Build the tool definition and its execute callback. */
export function createDeviceTool(ctx, config) {
  const cwdFor = async (exec) => {
    if (exec?.agent === undefined) return process.cwd()
    try {
      return await ctx.workingDirectory.ensure(exec.agent, exec.signal)
    } catch {
      return ctx.workingDirectory.defaultDirectory || process.cwd()
    }
  }

  return {
    name: 'android_device',
    description: DESCRIPTION,
    parameters: PARAMETERS,
    output: {
      schema: OUTPUT_SCHEMA,
      render(_args, value) {
        const lines = [value.message]
        if (value.tree) lines.push(value.tree)
        if (value.screenshotPath) lines.push(`screenshot: ${value.screenshotPath}`)
        return [{ type: 'text', text: lines.filter(Boolean).join('\n') }]
      },
    },
    timeoutMs: 120_000,
    async execute(args, exec) {
      const action = String(args.action || '')
      if (!ACTIONS.includes(action)) {
        return { ok: false, message: `unknown action: ${action}` }
      }
      try {
        if (action === 'devices') {
          const listing = await listDevices({
            adbPath: config.adbPath,
            serial: args.serial || config.serial,
            timeoutMs: config.timeoutMs,
          })
          const list = listing.devices.map((device) => `${device.serial}  state=${device.state}${device.model ? `  model=${device.model}` : ''}`)
          return {
            ok: true,
            message: listing.adb.available
              ? (list.length > 0 ? list.join('\n') : 'no devices')
              : `adb unavailable: ${listing.adb.error?.message || 'not found'}`,
          }
        }

        const { adb, device } = await resolveDevice(config, args.serial)
        const maxNodes = Math.max(10, Math.min(500, Number(args.maxNodes) || 180))

        if (action === 'screenshot' || action === 'layout') {
          const capture = await captureLayout(adb, device.serial, {
            timeoutMs: config.timeoutMs,
            includeSemantics: false,
          })
          const path = capture.screenshot.buffer === null
            ? undefined
            : await saveScreenshot(await cwdFor(exec), device.serial, capture.screenshot.buffer)
          const tree = action === 'layout'
            ? formatTree(capture.viewTree.root, maxNodes)
            : undefined
          const warning = capture.screenshot.error?.message
            || (capture.warnings.length > 0 ? capture.warnings.map((item) => item.message).join('; ') : '')
          return {
            ok: path !== undefined,
            message: [
              `${device.label} · ${device.serial}`,
              `app: ${capture.app?.packageName || '?'}${capture.app?.activity ? `/${capture.app.activity}` : ''}`,
              `screen: ${capture.screen.width}x${capture.screen.height}`,
              action === 'layout' ? `view nodes: ${capture.viewTree.count}` : '',
              path === undefined ? `screenshot failed: ${warning || 'no PNG data'}` : 'screenshot saved',
            ].filter(Boolean).join('\n'),
            ...(path === undefined ? {} : { screenshotPath: path }),
            ...(tree === undefined ? {} : { tree }),
          }
        }

        if (action === 'semantics') {
          const capture = await captureSemantics(adb, device.serial, {
            timeoutMs: Math.max(config.timeoutMs, 30_000),
          })
          return {
            ok: capture.semantics.error === undefined,
            message: [
              `${device.label} · ${device.serial}`,
              `semantics nodes: ${capture.semantics.count}`,
              capture.semantics.error ? `error: ${capture.semantics.error.message}` : '',
            ].filter(Boolean).join('\n'),
            ...(capture.semantics.error ? {} : { tree: formatTree(capture.semantics.root, maxNodes) }),
          }
        }

        if (action === 'tap') {
          const x = coordinate(args.x, 'x')
          const y = coordinate(args.y, 'y')
          const result = await runAdb(adb, device.serial, ['shell', 'input', 'tap', String(x), String(y)])
          return { ok: true, message: `tapped ${x},${y}${result.stdout.trim() ? `\n${result.stdout.trim()}` : ''}` }
        }

        if (action === 'swipe') {
          const x = coordinate(args.x, 'x')
          const y = coordinate(args.y, 'y')
          const x2 = coordinate(args.x2, 'x2')
          const y2 = coordinate(args.y2, 'y2')
          const duration = Math.max(50, Math.min(5_000, Number(args.duration) || 300))
          const result = await runAdb(adb, device.serial, ['shell', 'input', 'swipe', String(x), String(y), String(x2), String(y2), String(duration)])
          return { ok: true, message: `swiped ${x},${y} → ${x2},${y2} (${duration}ms)${result.stdout.trim() ? `\n${result.stdout.trim()}` : ''}` }
        }

        if (action === 'key') {
          const key = String(args.key || '').trim().toUpperCase()
          if (!/^[A-Z0-9_]+$/.test(key)) throw new Error('key must be a keyevent name')
          const event = key.startsWith('KEYCODE_') ? key : `KEYCODE_${key}`
          const result = await runAdb(adb, device.serial, ['shell', 'input', 'keyevent', event])
          return { ok: true, message: `sent ${event}${result.stdout.trim() ? `\n${result.stdout.trim()}` : ''}` }
        }

        if (action === 'text') {
          const text = String(args.text || '')
          if (text.length === 0) throw new Error('text is required')
          if (text.length > 2_000) throw new Error('text is too long')
          const escaped = text.replace(/\s/g, '%s')
          const result = await runAdb(adb, device.serial, ['shell', `input text ${shellQuote(escaped)}`])
          return { ok: true, message: `typed ${text.length} character(s)${result.stdout.trim() ? `\n${result.stdout.trim()}` : ''}` }
        }

        if (action === 'launch') {
          const packageName = String(args.package || '').trim()
          if (!/^[A-Za-z0-9_.]+$/.test(packageName)) throw new Error('package must be a valid package name')
          const result = await runAdb(adb, device.serial, ['shell', 'monkey', '-p', packageName, '-c', 'android.intent.category.LAUNCHER', '1'])
          return { ok: true, message: `launched ${packageName}${result.stdout.trim() ? `\n${result.stdout.trim()}` : ''}` }
        }

        if (action === 'start') {
          const component = String(args.component || '').trim()
          if (!/^[A-Za-z0-9_.]+\/[A-Za-z0-9_.$]+$/.test(component)) throw new Error('component must look like package/.Activity')
          const result = await runAdb(adb, device.serial, ['shell', 'am', 'start', '-n', component])
          return { ok: true, message: `started ${component}${result.stdout.trim() ? `\n${result.stdout.trim()}` : ''}` }
        }

        if (action === 'install') {
          const apk = String(args.apk || '').trim()
          if (!apk) throw new Error('apk path is required')
          const resolved = isAbsolute(apk) ? apk : join(await cwdFor(exec), apk)
          const info = await stat(resolved)
          if (!info.isFile()) throw new Error(`not a file: ${resolved}`)
          const result = await runAdb(adb, device.serial, ['install', '-r', resolved], 120_000)
          return { ok: true, message: `installed ${resolved}${result.stdout.trim() ? `\n${result.stdout.trim()}` : ''}` }
        }

        return { ok: false, message: `unsupported action: ${action}` }
      } catch (error) {
        return { ok: false, message: error instanceof Error ? error.message : String(error) }
      }
    },
  }
}
