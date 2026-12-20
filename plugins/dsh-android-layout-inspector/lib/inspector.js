/**
 * Host-side ADB capture engine for the Android Layout Inspector plugin.
 *
 * The engine deliberately uses only public Android debugging surfaces: `adb
 * devices`, `dumpsys activity top` (the native View hierarchy), `uiautomator
 * dump` (the accessibility/semantics hierarchy) and `screencap`. Android
 * Studio's own live Layout Inspector speaks a private, versioned transport;
 * these commands expose the same device state through the same ADB channel
 * without depending on a running Studio instance.
 */
import { execFile } from 'node:child_process'
import { existsSync } from 'node:fs'
import { homedir } from 'node:os'
import { join } from 'node:path'

const DEFAULT_TIMEOUT_MS = 15_000
const MAX_BUFFER_BYTES = 48 * 1024 * 1024
const MAX_VIEW_NODES = 8_000
const MAX_SEMANTIC_NODES = 8_000

/** A user-facing capture failure with a stable code and an actionable hint. */
export class InspectorError extends Error {
  constructor(code, message, options = {}) {
    super(message, options.cause === undefined ? undefined : { cause: options.cause })
    this.name = 'InspectorError'
    this.code = code
    this.hint = options.hint
    this.details = options.details
  }
}

/** Minimal process result used by the parser tests. */
function processError(command, args, error, stdout, stderr) {
  const failure = new Error(`${command} ${args.join(' ')} failed`)
  failure.cause = error
  failure.stdout = stdout
  failure.stderr = stderr
  failure.exitCode = typeof error.code === 'number' ? error.code : undefined
  failure.timedOut = Boolean(error.killed) || Boolean(error.signal)
  return failure
}

/**
 * Run one executable without a shell and return its stdout as a Buffer.
 * Passing every argument as a separate argv entry keeps a device serial or a
 * resource id from ever becoming shell syntax.
 */
function run(command, args, options = {}) {
  const timeout = options.timeoutMs ?? DEFAULT_TIMEOUT_MS
  const maxBuffer = options.maxBuffer ?? MAX_BUFFER_BYTES
  return new Promise((resolve, reject) => {
    execFile(
      command,
      args,
      { encoding: 'buffer', timeout, maxBuffer, windowsHide: true },
      (error, stdout, stderr) => {
        if (error) {
          reject(processError(command, args, error, stdout, stderr))
          return
        }
        resolve(stdout)
      },
    )
  })
}

/** Convert a process failure into a compact, user-safe message. */
function describeProcessFailure(error) {
  if (error?.timedOut) return 'ADB command timed out'
  if (error?.cause?.code === 'ENOENT') return 'ADB executable was not found'
  const stderr = Buffer.isBuffer(error?.stderr) ? error.stderr.toString('utf8') : String(error?.stderr ?? '')
  const trimmed = stderr.trim()
  if (trimmed.length > 0) return trimmed.slice(0, 600)
  return error?.message ?? 'ADB command failed'
}

/** Candidate `adb` locations tried when PATH has no usable executable. */
function adbCandidates(configPath) {
  const candidates = []
  const add = (path, source) => {
    if (typeof path !== 'string' || path.trim().length === 0) return
    const normalized = path.replace(/^"(.*)"$/, '$1')
    if (!candidates.some((entry) => entry.path.toLowerCase() === normalized.toLowerCase())) {
      candidates.push({ path: normalized, source })
    }
  }
  add(configPath, 'config')
  add(process.env.ADB_PATH, 'ADB_PATH')
  add(process.env.ANDROID_HOME ? join(process.env.ANDROID_HOME, 'platform-tools', 'adb.exe') : '', 'ANDROID_HOME')
  add(process.env.ANDROID_SDK_ROOT ? join(process.env.ANDROID_SDK_ROOT, 'platform-tools', 'adb.exe') : '', 'ANDROID_SDK_ROOT')
  add(process.env.LOCALAPPDATA ? join(process.env.LOCALAPPDATA, 'Android', 'Sdk', 'platform-tools', 'adb.exe') : '', 'LOCALAPPDATA')
  add(process.env.USERPROFILE ? join(process.env.USERPROFILE, 'AppData', 'Local', 'Android', 'Sdk', 'platform-tools', 'adb.exe') : '', 'USERPROFILE')
  add('/usr/local/bin/adb', 'common path')
  add('/opt/homebrew/bin/adb', 'common path')
  add(join(homedir(), 'Library', 'Android', 'sdk', 'platform-tools', 'adb'), 'common path')
  add(join(homedir(), 'Android', 'Sdk', 'platform-tools', 'adb'), 'common path')
  add('adb', 'PATH')
  return candidates
}

/**
 * Resolve a usable ADB executable. A configured path wins; otherwise known SDK
 * locations are checked and finally the PATH command is probed.
 */
export async function resolveAdb(config = {}) {
  const candidates = adbCandidates(config.adbPath ?? '')
  const attempts = []
  for (const candidate of candidates) {
    if (candidate.path.includes('/') || candidate.path.includes('\\') || candidate.source === 'PATH') {
      if (candidate.path !== 'adb' && !existsSync(candidate.path)) {
        attempts.push(`${candidate.path} (missing)`)
        continue
      }
    }
    try {
      const stdout = await run(candidate.path, ['version'], { timeoutMs: 5_000, maxBuffer: 1_024 * 1024 })
      return {
        command: candidate.path,
        source: candidate.source,
        version: stdout.toString('utf8').split(/\r?\n/).find((line) => line.trim().length > 0) ?? '',
        candidates,
      }
    } catch {
      attempts.push(`${candidate.path} (not runnable)`)
    }
  }
  throw new InspectorError(
    'ADB_NOT_FOUND',
    '未找到可用的 adb 可执行文件。',
    {
      hint: '请安装 Android SDK Platform-Tools，或在插件配置中设置 adbPath。',
      details: { attempts, candidates: candidates.map((entry) => entry.path) },
    },
  )
}

/** Whether a device state can accept capture commands. */
function isOnline(device) {
  return device.state === 'device'
}

/** Parse one `adb devices -l` output into device records. */
export function parseAdbDevices(text) {
  const devices = []
  for (const rawLine of String(text).split(/\r?\n/)) {
    const line = rawLine.trim()
    if (line.length === 0 || line === 'List of devices attached' || line.startsWith('*')) continue
    const match = line.match(/^(.*?)\s+(device|offline|unauthorized|recovery|bootloader|sideload|connecting|authorizing|no permissions)(?:\s+(.*))?$/)
    if (match === null) continue
    const serial = match[1].trim()
    if (serial.length === 0) continue
    const state = match[2]
    const tail = match[3] ?? ''
    const fields = {}
    for (const token of tail.split(/\s+/)) {
      const separator = token.indexOf(':')
      if (separator > 0) fields[token.slice(0, separator)] = token.slice(separator + 1)
    }
    const rawModel = fields.model ? fields.model.replace(/_/g, ' ') : undefined
    let model = rawModel
    if (rawModel !== undefined) {
      try {
        model = decodeURIComponent(rawModel)
      } catch {
        model = rawModel
      }
    }
    devices.push({
      serial,
      state,
      online: state === 'device',
      model,
      product: fields.product,
      device: fields.device,
      transportId: fields.transport_id,
      label: model || fields.product || serial,
      shortSerial: serial.length > 24 ? `${serial.slice(0, 24)}…` : serial,
    })
  }
  const stateRank = (device) => (isOnline(device) ? 0 : device.state === 'unauthorized' ? 1 : 2)
  devices.sort((left, right) => stateRank(left) - stateRank(right) || left.label.localeCompare(right.label))
  return devices
}

/** List devices plus the ADB resolution diagnostics the panel needs. */
export async function listDevices(config = {}) {
  let adb
  try {
    adb = await resolveAdb(config)
  } catch (error) {
    return {
      adb: {
        available: false,
        path: config.adbPath || null,
        source: null,
        error: {
          code: error.code ?? 'ADB_NOT_FOUND',
          message: error.message,
          hint: error.hint,
          details: error.details,
        },
      },
      devices: [],
      selected: null,
    }
  }
  try {
    const stdout = await run(adb.command, ['devices', '-l'], { timeoutMs: config.timeoutMs ?? DEFAULT_TIMEOUT_MS })
    const devices = parseAdbDevices(stdout.toString('utf8'))
    const online = devices.find(isOnline)
    return {
      adb: { available: true, path: adb.command, source: adb.source, version: adb.version },
      devices,
      selected: (config.serial && devices.some((device) => device.serial === config.serial) ? config.serial : online?.serial) ?? null,
    }
  } catch (error) {
    return {
      adb: {
        available: true,
        path: adb.command,
        source: adb.source,
        version: adb.version,
        error: {
          code: 'ADB_DEVICES_FAILED',
          message: describeProcessFailure(error),
          hint: '请确认 adb server 已启动，或重新插拔设备后重试。',
        },
      },
      devices: [],
      selected: null,
    }
  }
}

/** Run one adb command against a serial; throws a structured error on failure. */
async function adbShell(adb, serial, args, options = {}) {
  try {
    return await run(adb.command, ['-s', serial, ...args], options)
  } catch (error) {
    throw new InspectorError('ADB_COMMAND_FAILED', describeProcessFailure(error), {
      hint: '设备可能已断开、锁屏或拒绝调试授权。',
      details: { command: ['adb', '-s', serial, ...args].join(' ') },
      cause: error,
    })
  }
}

/** Parse `[key]: [value]` output from `getprop`. */
export function parseProperties(text) {
  const values = {}
  for (const line of String(text).split(/\r?\n/)) {
    const match = line.match(/^\[([^\]]+)\]:\s*\[(.*)\]$/)
    if (match !== null) values[match[1]] = match[2]
  }
  return values
}

/** Read the hardware facts displayed beside the screenshot. */
async function readDeviceProperties(adb, serial, timeoutMs) {
  try {
    const stdout = await adbShell(adb, serial, ['shell', 'getprop'], { timeoutMs, maxBuffer: 4 * 1024 * 1024 })
    const props = parseProperties(stdout.toString('utf8'))
    return {
      model: props['ro.product.model'] || props['ro.product.vendor.model'],
      manufacturer: props['ro.product.manufacturer'],
      release: props['ro.build.version.release'],
      sdk: Number.parseInt(props['ro.build.version.sdk'] ?? '', 10),
      abi: props['ro.product.cpu.abi'],
    }
  } catch {
    return {}
  }
}

/** Read the density override when one exists, otherwise the physical density. */
async function readDensity(adb, serial, timeoutMs) {
  try {
    const stdout = await adbShell(adb, serial, ['shell', 'wm', 'density'], { timeoutMs: 8_000 })
    const text = stdout.toString('utf8')
    const override = text.match(/Override density:\s*(\d+)/i)
    const physical = text.match(/Physical density:\s*(\d+)/i)
    return Number.parseInt(override?.[1] ?? physical?.[1] ?? '', 10) || undefined
  } catch {
    return undefined
  }
}

/** Read the physical/override display size when the screenshot is unavailable. */
async function readDisplaySize(adb, serial, timeoutMs) {
  try {
    const stdout = await adbShell(adb, serial, ['shell', 'wm', 'size'], { timeoutMs: 8_000 })
    const text = stdout.toString('utf8')
    const override = text.match(/Override size:\s*(\d+)x(\d+)/i)
    const physical = text.match(/Physical size:\s*(\d+)x(\d+)/i)
    const width = Number.parseInt(override?.[1] ?? physical?.[1] ?? '', 10)
    const height = Number.parseInt(override?.[2] ?? physical?.[2] ?? '', 10)
    return width > 0 && height > 0 ? { width, height } : undefined
  } catch {
    return undefined
  }
}

/** Read PNG dimensions from the IHDR chunk without decoding pixels. */
export function pngSize(buffer) {
  if (!Buffer.isBuffer(buffer) || buffer.length < 24) return undefined
  if (buffer[0] !== 0x89 || buffer.toString('ascii', 1, 4) !== 'PNG') return undefined
  if (buffer.toString('ascii', 12, 16) !== 'IHDR') return undefined
  const width = buffer.readUInt32BE(16)
  const height = buffer.readUInt32BE(20)
  return width > 0 && height > 0 ? { width, height } : undefined
}

/** Normalize a screencap response to the PNG payload and its dimensions. */
function asPng(buffer) {
  const signature = Buffer.from([0x89, 0x50, 0x4e, 0x47])
  const start = buffer.indexOf(signature)
  const png = start >= 0 ? buffer.subarray(start) : buffer
  const size = pngSize(png)
  return size === undefined ? undefined : { buffer: png, size }
}

/** Capture a PNG screenshot; `exec-out` is retried through a device file. */
async function captureScreenshot(adb, serial, timeoutMs) {
  const failures = []
  try {
    const buffer = await adbShell(adb, serial, ['exec-out', 'screencap', '-p'], {
      timeoutMs: Math.max(timeoutMs, 12_000),
      maxBuffer: 32 * 1024 * 1024,
    })
    const png = asPng(buffer)
    if (png !== undefined) return png
    failures.push('exec-out screencap returned no PNG data')
  } catch (error) {
    failures.push(describeProcessFailure(error))
  }

  const remoteFile = `/data/local/tmp/dsh-screen-${process.pid}-${Date.now()}.png`
  try {
    await adbShell(adb, serial, ['shell', 'rm', '-f', remoteFile], { timeoutMs: 5_000 }).catch(() => {})
    await adbShell(adb, serial, ['shell', 'screencap', '-p', remoteFile], {
      timeoutMs: Math.max(timeoutMs, 15_000),
    })
    const buffer = await adbShell(adb, serial, ['exec-out', 'cat', remoteFile], {
      timeoutMs: Math.max(timeoutMs, 12_000),
      maxBuffer: 32 * 1024 * 1024,
    })
    const png = asPng(buffer)
    if (png !== undefined) return png
    failures.push('device-file screencap returned no PNG data')
  } catch (error) {
    failures.push(describeProcessFailure(error))
  } finally {
    await adbShell(adb, serial, ['shell', 'rm', '-f', remoteFile], { timeoutMs: 5_000 }).catch(() => {})
  }

  return {
    buffer: null,
    error: {
      code: 'SCREENSHOT_FAILED',
      message: failures.filter(Boolean).join(' · ').slice(0, 600) || 'screencap returned no PNG data',
      hint: '应用可能启用了 FLAG_SECURE，或设备暂时无响应。',
      details: { attempts: failures },
    },
  }
}

/** Convert an Android `[left,top][right,bottom]` bounds attribute. */
export function parseBounds(value) {
  if (typeof value !== 'string') return undefined
  const match = value.match(/^\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]$/)
  if (match === null) return undefined
  const left = Number.parseInt(match[1], 10)
  const top = Number.parseInt(match[2], 10)
  const right = Number.parseInt(match[3], 10)
  const bottom = Number.parseInt(match[4], 10)
  return {
    left,
    top,
    right,
    bottom,
    width: Math.max(0, right - left),
    height: Math.max(0, bottom - top),
  }
}

/** Short class name suitable for a dense tree row. */
export function shortClassName(className) {
  if (typeof className !== 'string' || className.length === 0) return '(unknown)'
  const lastDot = className.lastIndexOf('.')
  return lastDot >= 0 ? className.slice(lastDot + 1) : className
}

/** Decode the five predefined XML entities and numeric character references. */
export function decodeXmlEntities(value) {
  return String(value)
    .replace(/&#x([0-9a-fA-F]+);/g, (_, hex) => String.fromCodePoint(Number.parseInt(hex, 16)))
    .replace(/&#(\d+);/g, (_, dec) => String.fromCodePoint(Number.parseInt(dec, 10)))
    .replace(/&quot;/g, '"')
    .replace(/&apos;/g, "'")
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&amp;/g, '&')
}

/** Parse the attribute section of one XML start tag. */
function parseXmlAttributes(source) {
  const attributes = {}
  const pattern = /([A-Za-z_][\w:.-]*)\s*=\s*(?:"([^"]*)"|'([^']*)')/g
  let match
  while ((match = pattern.exec(source)) !== null) {
    attributes[match[1]] = decodeXmlEntities(match[2] ?? match[3] ?? '')
  }
  return attributes
}

/** Build the serializable subset of one `uiautomator` node. */
function semanticNode(attributes, index) {
  const bounds = parseBounds(attributes.bounds)
  const className = attributes.class ?? ''
  const resourceId = attributes['resource-id'] ?? ''
  const text = attributes.text ?? ''
  const desc = attributes['content-desc'] ?? ''
  const hint = attributes.hint ?? ''
  const idShort = resourceId.includes('/') ? resourceId.slice(resourceId.lastIndexOf('/') + 1) : resourceId
  const drawingOrder = Number.parseInt(attributes['drawing-order'] ?? '', 10)
  const node = {
    id: `s${index}`,
    kind: 'semantic',
    className,
    shortClass: shortClassName(className),
    index: Number.parseInt(attributes.index ?? '', 10) || 0,
    package: attributes.package ?? '',
    resourceId,
    idShort,
    text,
    desc,
    hint,
    bounds,
    boundsLabel: attributes.bounds ?? '',
    clickable: attributes.clickable === 'true',
    longClickable: attributes['long-clickable'] === 'true',
    scrollable: attributes.scrollable === 'true',
    enabled: attributes.enabled !== 'false',
    focusable: attributes.focusable === 'true',
    focused: attributes.focused === 'true',
    selected: attributes.selected === 'true',
    checked: attributes.checked === 'true',
    checkable: attributes.checkable === 'true',
    password: attributes.password === 'true',
    visible: bounds !== undefined && bounds.width > 0 && bounds.height > 0,
    drawingOrder: Number.isFinite(drawingOrder) ? drawingOrder : undefined,
    naf: attributes.NAF === 'true' ? true : undefined,
  }
  if (node.visible === false) node.visible = false
  return node
}

/**
 * Parse a `uiautomator dump` document into a plain JSON tree.
 * The document is a regular subset of XML (hierarchy + self-closing node tags),
 * so a small purpose-built scanner keeps the plugin dependency-free.
 */
export function parseUiAutomatorXml(xml) {
  const source = String(xml)
  const stack = []
  let root = null
  let count = 0
  let truncated = false
  let rotation
  let cursor = 0

  while (cursor < source.length) {
    const start = source.indexOf('<', cursor)
    if (start < 0) break
    const end = source.indexOf('>', start + 1)
    if (end < 0) break
    cursor = end + 1
    const tag = source.slice(start + 1, end).trim()
    if (tag.length === 0 || tag.startsWith('?') || tag.startsWith('!')) continue
    if (tag.startsWith('/')) {
      if (stack.length > 0) stack.pop()
      continue
    }
    const selfClosing = tag.endsWith('/')
    const body = selfClosing ? tag.slice(0, -1) : tag
    const nameEnd = body.search(/\s/)
    const name = nameEnd < 0 ? body : body.slice(0, nameEnd)
    const attributes = parseXmlAttributes(nameEnd < 0 ? '' : body.slice(nameEnd))
    if (name === 'hierarchy') {
      rotation = Number.parseInt(attributes.rotation ?? '', 10)
      if (!selfClosing) stack.push({ kind: 'hierarchy', children: [] })
      continue
    }
    if (name !== 'node') continue
    if (count >= MAX_SEMANTIC_NODES) {
      truncated = true
      continue
    }
    const node = semanticNode(attributes, count)
    count += 1
    const parent = stack.length > 0 ? stack[stack.length - 1] : null
    if (parent === null || parent.kind === 'hierarchy') {
      node.children = []
      if (parent !== null) parent.children.push(node)
      if (root === null) root = node
    } else {
      node.children = []
      parent.children.push(node)
    }
    if (!selfClosing) stack.push(node)
  }

  if (root === null) {
    throw new InspectorError('EMPTY_SEMANTICS', '设备返回了空的界面层级。', {
      hint: '请解锁设备并等待当前页面稳定后重试。',
    })
  }
  return {
    root,
    count,
    truncated,
    rotation: Number.isFinite(rotation) ? rotation : undefined,
  }
}

/** Parse the `View Hierarchy:` section from `dumpsys activity top`. */
export function parseViewHierarchy(text) {
  const lines = String(text).replace(/\r\n/g, '\n').split('\n')
  let header = -1
  for (let index = 0; index < lines.length; index += 1) {
    if (lines[index].trim() === 'View Hierarchy:') {
      header = index
      break
    }
  }
  if (header < 0) {
    return { root: null, count: 0, truncated: false }
  }

  let baseIndent = -1
  const roots = []
  const stack = []
  let count = 0
  let truncated = false
  let activity

  for (let index = header + 1; index < lines.length; index += 1) {
    const line = lines[index]
    if (line.trim().length === 0) continue
    const indentMatch = line.match(/^(\s*)(\S.*)$/)
    if (indentMatch === null) break
    const indent = indentMatch[1].length
    const content = indentMatch[2]
    if (baseIndent < 0) baseIndent = indent
    if (indent < baseIndent) break
    if (!content.includes('{') || content.endsWith(':')) break
    if (count >= MAX_VIEW_NODES) {
      truncated = true
      break
    }

    const match = content.match(/^([A-Za-z0-9_.$]+)\{([^}]*)\}(?:\[([^\]]*)\])?/)
    if (match === null) break
    const className = match[1]
    const body = match[2]
    if (activity === undefined && match[3]) activity = match[3]
    const boundsMatch = body.match(/(-?\d+),(-?\d+)-(-?\d+),(-?\d+)/)
    if (boundsMatch === null) continue
    const left = Number.parseInt(boundsMatch[1], 10)
    const top = Number.parseInt(boundsMatch[2], 10)
    const right = Number.parseInt(boundsMatch[3], 10)
    const bottom = Number.parseInt(boundsMatch[4], 10)
    const bounds = {
      left,
      top,
      right,
      bottom,
      width: Math.max(0, right - left),
      height: Math.max(0, bottom - top),
    }
    const hashMatch = body.match(/^([0-9a-fA-F]+)\s+/)
    const flagsMatch = body.match(/^[0-9a-fA-F]+\s+(\S+)(?:\s+(\S+))?/)
    const flagToken = flagsMatch?.[1] ?? ''
    const stateToken = flagsMatch?.[2] ?? ''
    const namedId = body.match(/#([0-9a-fA-F]+)\s+([\w.]+:id\/[\w.-]+)/)
    const aidId = body.match(/aid=(\d+)/)
    const hexId = body.match(/#([0-9a-fA-F]+)/)
    let resourceId = ''
    if (namedId !== null) resourceId = namedId[2]
    else if (aidId !== null) resourceId = `@id/${aidId[1]}`
    else if (hexId !== null) resourceId = `#${hexId[1]}`
    const idShort = resourceId.includes('/') ? resourceId.slice(resourceId.lastIndexOf('/') + 1) : resourceId
    const visibility = flagToken.startsWith('G') ? 'gone' : flagToken.startsWith('I') ? 'invisible' : 'visible'
    const node = {
      id: `v${count}`,
      kind: 'view',
      className,
      shortClass: shortClassName(className),
      resourceId,
      idShort,
      bounds,
      boundsLabel: `${left},${top}-${right},${bottom}`,
      visibility,
      visible: visibility === 'visible' && bounds.width > 0 && bounds.height > 0,
      clickable: flagToken.includes('C'),
      focusable: flagToken.includes('F'),
      enabled: flagToken.includes('E'),
      selected: flagToken.includes('S'),
      longClickable: flagToken.includes('L'),
      hash: hashMatch?.[1],
      flags: [flagToken, stateToken].filter(Boolean).join(' '),
      activity: match[3],
      children: [],
    }
    count += 1
    const depth = Math.max(0, Math.round((indent - baseIndent) / 2))
    if (depth === 0) {
      roots.push(node)
      stack.length = 0
      stack.push(node)
    } else {
      if (stack.length > depth) stack.length = depth
      while (stack.length < depth) stack.push(stack[stack.length - 1] ?? null)
      const parent = stack[depth - 1]
      if (parent) parent.children.push(node)
      else roots.push(node)
      stack[depth] = node
      stack.length = depth + 1
    }
  }

  let root = roots[0] ?? null
  if (roots.length > 1) {
    root = {
      id: 'v-root',
      kind: 'view',
      className: 'Window',
      shortClass: 'Window',
      resourceId: '',
      idShort: '',
      bounds: roots.reduce(
        (area, node) => ({
          left: Math.min(area.left, node.bounds.left),
          top: Math.min(area.top, node.bounds.top),
          right: Math.max(area.right, node.bounds.right),
          bottom: Math.max(area.bottom, node.bounds.bottom),
          width: Math.max(area.right, node.bounds.right) - Math.min(area.left, node.bounds.left),
          height: Math.max(area.bottom, node.bounds.bottom) - Math.min(area.top, node.bounds.top),
        }),
        { left: Infinity, top: Infinity, right: -Infinity, bottom: -Infinity, width: 0, height: 0 },
      ),
      boundsLabel: '',
      visibility: 'visible',
      visible: true,
      clickable: false,
      focusable: false,
      enabled: true,
      selected: false,
      flags: '',
      children: roots,
    }
  }
  return { root, count, truncated, activity }
}

/** Parse the top resumed activity from `dumpsys activity top`. */
export function parseTopActivity(text) {
  const source = String(text)
  const match = source.match(/^\s*ACTIVITY\s+([^\s]+)/m)
  if (match === null) return undefined
  const component = match[1]
  const slash = component.indexOf('/')
  if (slash < 0) return { packageName: component, activity: component, component }
  const packageName = component.slice(0, slash)
  const activityName = component.slice(slash + 1)
  return {
    packageName,
    activity: activityName.startsWith('.') ? `${packageName}${activityName}` : activityName,
    component,
  }
}

/**
 * Parse the currently focused component from `dumpsys window`.
 * This is more reliable than `dumpsys activity top` on devices where the
 * focused app is not the first task in the activity manager's dump.
 */
export function parseFocusedComponent(text) {
  const source = String(text)
  const current = source.match(/mCurrentFocus=Window\{([^}]*)\}/)
  if (current !== null) {
    const match = current[1].match(/([A-Za-z0-9_.]+)\/([A-Za-z0-9_.$]+)/)
    if (match === null) return undefined
    const packageName = match[1]
    const activity = match[2].startsWith('.') ? `${packageName}${match[2]}` : match[2]
    return { packageName, activity, component: `${packageName}/${activity}` }
  }
  const patterns = [
    /mFocusedApp=ActivityRecord\{[^}]*?\s+([A-Za-z0-9_.]+)\/([A-Za-z0-9_.$]+)[^}]*\}/,
    /mFocusedWindow=Window\{[^}]*?\s+([A-Za-z0-9_.]+)\/([A-Za-z0-9_.$]+)[^}]*\}/,
  ]
  for (const pattern of patterns) {
    const match = source.match(pattern)
    if (match === null) continue
    const packageName = match[1]
    const activity = match[2].startsWith('.') ? `${packageName}${match[2]}` : match[2]
    return { packageName, activity, component: `${packageName}/${activity}` }
  }
  return undefined
}

/**
 * Read the accessibility hierarchy, retrying once with `--compressed` when the
 * first dump produces no file. The retry exists because `uiautomator` reports
 * success with an empty result while the foreground window is animating.
 */
async function readSemantics(adb, serial, timeoutMs) {
  const warnings = []
  const xmlFile = `/data/local/tmp/dsh-layout-${process.pid}-${Date.now()}.xml`
  const dumpTimeout = Math.max(timeoutMs, 30_000)
  let semantics = null
  let failure = null
  try {
    await adbShell(adb, serial, ['shell', 'rm', '-f', xmlFile], { timeoutMs: 5_000 }).catch(() => {})
    let dumpOutput = ''
    let dumpError = null
    for (const extra of [[], ['--compressed']]) {
      try {
        const stdout = await adbShell(adb, serial, ['shell', 'uiautomator', 'dump', ...extra, xmlFile], {
          timeoutMs: dumpTimeout,
        })
        dumpOutput = stdout.toString('utf8').trim()
        const stat = await adbShell(adb, serial, ['shell', 'ls', '-l', xmlFile], { timeoutMs: 8_000 })
        if (!stat.toString('utf8').includes(xmlFile)) {
          throw new InspectorError('UIAUTOMATOR_BUSY', 'uiautomator 未生成层级文件。', {
            hint: '当前界面可能持续动画或处于锁屏状态，请稍后重试。',
            details: { output: dumpOutput.slice(0, 400) },
          })
        }
        dumpError = null
        break
      } catch (error) {
        dumpError = error
      }
    }
    if (dumpError !== null) throw dumpError
    const xml = await adbShell(adb, serial, ['exec-out', 'cat', xmlFile], {
      timeoutMs: Math.max(timeoutMs, 15_000),
      maxBuffer: 24 * 1024 * 1024,
    })
    const text = xml.toString('utf8').replace(/^\uFEFF/, '')
    if (!text.includes('<hierarchy')) {
      throw new InspectorError('EMPTY_SEMANTICS', 'uiautomator 未返回界面层级。', {
        hint: '请解锁设备并等待当前页面稳定后重试。',
        details: { output: dumpOutput.slice(0, 400) },
      })
    }
    semantics = parseUiAutomatorXml(text)
  } catch (error) {
    failure = {
      code: error.code ?? 'UIAUTOMATOR_FAILED',
      message: error.message ?? 'uiautomator dump 失败',
      hint: error.hint ?? '请确认设备已解锁，并允许 USB 调试。',
      ...(error.details === undefined ? {} : { details: error.details }),
    }
    warnings.push(failure)
  } finally {
    await adbShell(adb, serial, ['shell', 'rm', '-f', xmlFile], { timeoutMs: 5_000 }).catch(() => {})
  }
  return {
    semantics: {
      root: semantics?.root ?? null,
      count: semantics?.count ?? 0,
      truncated: semantics?.truncated ?? false,
      rotation: semantics?.rotation,
      loaded: true,
      error: semantics === null ? failure : undefined,
    },
    warnings,
  }
}

/** Capture only the semantics hierarchy for the panel's on-demand tab. */
export async function captureSemantics(adb, serial, options = {}) {
  const started = Date.now()
  const result = await readSemantics(adb, serial, options.timeoutMs ?? DEFAULT_TIMEOUT_MS)
  return {
    capturedAt: new Date().toISOString(),
    durationMs: Date.now() - started,
    serial,
    semantics: result.semantics,
    warnings: result.warnings,
  }
}

/**
 * Capture just the focused native View tree, without a screenshot or device
 * properties. This is the fast polling path for moving live overlays.
 */
export async function captureBounds(adb, serial, options = {}) {
  const timeoutMs = options.timeoutMs ?? DEFAULT_TIMEOUT_MS
  const started = Date.now()
  const warnings = []
  const [windowOutput, displaySize] = await Promise.all([
    adbShell(adb, serial, ['shell', 'dumpsys', 'window'], {
      timeoutMs: Math.max(timeoutMs, 8_000),
      maxBuffer: 16 * 1024 * 1024,
    }).catch(() => null),
    readDisplaySize(adb, serial, timeoutMs),
  ])
  const focus = windowOutput === null ? undefined : parseFocusedComponent(windowOutput.toString('utf8'))
  let activityOutput = null
  let usedFocus = false
  if (focus !== undefined) {
    activityOutput = await adbShell(adb, serial, ['shell', 'dumpsys', 'activity', focus.component], {
      timeoutMs: Math.max(timeoutMs, 12_000),
      maxBuffer: 24 * 1024 * 1024,
    }).catch(() => null)
    usedFocus = activityOutput !== null && activityOutput.toString('utf8').includes('View Hierarchy:')
  }
  if (!usedFocus) {
    activityOutput = await adbShell(adb, serial, ['shell', 'dumpsys', 'activity', 'top'], {
      timeoutMs: Math.max(timeoutMs, 20_000),
      maxBuffer: 24 * 1024 * 1024,
    }).catch((error) => {
      warnings.push({
        code: 'DUMP_VIEW_FAILED',
        message: describeProcessFailure(error),
        hint: '原生控件树不可用。',
      })
      return null
    })
  }
  const text = activityOutput === null ? '' : activityOutput.toString('utf8')
  const viewTree = parseViewHierarchy(text)
  return {
    capturedAt: new Date().toISOString(),
    durationMs: Date.now() - started,
    serial,
    screen: displaySize ?? { width: 0, height: 0 },
    app: usedFocus ? focus : parseTopActivity(text),
    viewTree: {
      root: viewTree.root,
      count: viewTree.count,
      truncated: viewTree.truncated,
    },
    warnings,
  }
}

/**
 * Capture the current screen of one device: screenshot, native View hierarchy,
 * device facts, and (when requested) the accessibility hierarchy.
 * The caller owns screenshot retention; this function returns the raw PNG so
 * the route can decide its cache lifetime.
 */
export async function captureLayout(adb, serial, options = {}) {
  const timeoutMs = options.timeoutMs ?? DEFAULT_TIMEOUT_MS
  const started = Date.now()
  const warnings = []
  const includeSemantics = options.includeSemantics === true

  const [screenshot, windowOutput, properties, density] = await Promise.all([
    captureScreenshot(adb, serial, timeoutMs),
    adbShell(adb, serial, ['shell', 'dumpsys', 'window'], {
      timeoutMs: Math.max(timeoutMs, 8_000),
      maxBuffer: 16 * 1024 * 1024,
    }).catch(() => null),
    readDeviceProperties(adb, serial, timeoutMs),
    readDensity(adb, serial, timeoutMs),
  ])

  if (screenshot.error) {
    warnings.push(screenshot.error)
  }

  const focus = windowOutput === null ? undefined : parseFocusedComponent(windowOutput.toString('utf8'))
  let activityOutput = null
  let usedFocus = false
  if (focus !== undefined) {
    activityOutput = await adbShell(adb, serial, ['shell', 'dumpsys', 'activity', focus.component], {
      timeoutMs: Math.max(timeoutMs, 12_000),
      maxBuffer: 24 * 1024 * 1024,
    }).catch(() => null)
    usedFocus = activityOutput !== null && activityOutput.toString('utf8').includes('View Hierarchy:')
  }
  if (!usedFocus) {
    activityOutput = await adbShell(adb, serial, ['shell', 'dumpsys', 'activity', 'top'], {
      timeoutMs: Math.max(timeoutMs, 20_000),
      maxBuffer: 24 * 1024 * 1024,
    }).catch((error) => {
      warnings.push({
        code: 'DUMP_VIEW_FAILED',
        message: describeProcessFailure(error),
        hint: '原生控件树不可用，但仍可查看截图与语义树。',
      })
      return null
    })
  }

  let semantics = {
    root: null,
    count: 0,
    truncated: false,
    loaded: false,
  }
  if (includeSemantics) {
    const result = await readSemantics(adb, serial, timeoutMs)
    semantics = result.semantics
    warnings.push(...result.warnings)
  }

  const topText = activityOutput === null ? '' : activityOutput.toString('utf8')
  const viewTree = parseViewHierarchy(topText)
  const topActivity = usedFocus ? focus : parseTopActivity(topText)
  const screen =
    screenshot.size ??
    (await readDisplaySize(adb, serial, timeoutMs)) ?? {
      width: 0,
      height: 0,
    }

  if (viewTree.root === null && activityOutput !== null) {
    warnings.push({
      code: 'EMPTY_VIEW_TREE',
      message: '未从 dumpsys 中解析到原生控件树。',
      hint: 'Compose 或无界面应用通常只有语义树；可切换到“语义树”后加载。',
    })
  }

  return {
    capturedAt: new Date().toISOString(),
    durationMs: Date.now() - started,
    serial,
    device: {
      serial,
      ...properties,
    },
    screen: {
      ...screen,
      densityDpi: density,
      density: density === undefined ? undefined : Number((density / 160).toFixed(2)),
    },
    app: {
      ...(topActivity ?? {}),
      packageName: topActivity?.packageName ?? semantics?.root?.package ?? undefined,
    },
    screenshot,
    viewTree: {
      root: viewTree.root,
      count: viewTree.count,
      truncated: viewTree.truncated,
    },
    semantics,
    warnings,
  }
}
