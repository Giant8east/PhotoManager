window.__ModuleLoader__.load({
  id: '@local/dsh-android-layout-inspector',
  factory(require) {
    const React = require('react')
    const h = React.createElement

    const PANEL_ID = 'android-layout-inspector'
    const NS = 'android-layout-inspector'
    const API = '/api/android-layout-inspector'
    const AUTO_KEY = 'dsh.android-layout-inspector.auto'
    const SERIAL_KEY = 'dsh.android-layout-inspector.serial'
    const MAX_TREE_ROWS = 600

    const zh = {
      'panel.title': '布局检查器',
      'app.badge': 'ADB',
      'app.title': '布局检查器',
      'app.subtitle': '通过 ADB 查看已连接 Android 设备的界面层级、控件属性与实时截图。',
      'actions.refresh': '刷新',
      'actions.retry': '重试',
      'actions.auto': '自动刷新',
      'actions.detect': '重新检测',
      'actions.copySelector': '复制选择器',
      'actions.copied': '已复制',
      'actions.copyFailed': '复制失败',
      'device.label': '设备',
      'device.select': '选择设备',
      'device.none': '未检测到设备',
      'device.refresh': '刷新设备',
      'device.online': '已连接',
      'device.unauthorized': '待授权',
      'device.offline': '离线',
      'status.connected': '已连接',
      'status.capturing': '抓取中',
      'status.failed': '连接异常',
      'status.idle': '等待连接',
      'status.updated': '更新于 {time}',
      'status.duration': '耗时 {seconds}s',
      'meta.android': 'Android {release} · API {sdk}',
      'meta.resolution': '{width} × {height}',
      'meta.density': '{density} dpi',
      'meta.activity': '当前界面',
      'meta.package': '包名',
      'meta.adb': 'ADB',
      'tabs.views': '控件树',
      'tabs.semantics': '语义树',
      'tree.title': '界面层级',
      'tree.count': '{count} 个节点',
      'tree.search': '搜索类名、ID、文本或描述',
      'tree.clearSearch': '清除搜索',
      'tree.empty': '暂无层级数据',
      'tree.emptyHint': '解锁设备并等待页面稳定后刷新。',
      'tree.semanticsLoading': '正在读取语义树…',
      'tree.semanticsEmpty': '语义树尚未加载',
      'tree.loadSemantics': '加载语义树',
      'tree.reloadSemantics': '刷新语义树',
      'tree.noMatch': '没有匹配的节点',
      'tree.noMatchHint': '尝试更短的关键词。',
      'tree.capped': '仅显示前 {count} 个匹配节点',
      'tree.nativeHint': '来自 dumpsys 的原生 View 层级',
      'tree.semanticHint': '来自 uiautomator 的语义层级',
      'details.title': '节点详情',
      'details.empty': '选择一个节点',
      'details.emptyHint': '在左侧树或预览中点按任意区域，查看类名、ID、文本、边界与状态。',
      'details.parent': '父级链',
      'details.attributes': '属性',
      'details.selector': '选择器',
      'fields.type': '类型',
      'fields.class': '类名',
      'fields.id': '资源 ID',
      'fields.text': '文本',
      'fields.desc': '内容描述',
      'fields.hint': '提示',
      'fields.package': '包名',
      'fields.bounds': '边界',
      'fields.size': '尺寸',
      'fields.visible': '可见',
      'fields.clickable': '可点击',
      'fields.longClickable': '可长按',
      'fields.scrollable': '可滚动',
      'fields.enabled': '启用',
      'fields.focused': '聚焦',
      'fields.selected': '选中',
      'fields.checked': '勾选',
      'fields.password': '密码',
      'fields.drawingOrder': '绘制顺序',
      'fields.flags': '标志',
      'fields.hash': '哈希',
      'fields.activity': '所属界面',
      'fields.index': '索引',
      'fields.rotation': '旋转',
      'fields.packageName': '包名',
      'fields.state': '状态',
      'type.view': '原生控件',
      'type.semantics': '语义节点',
      'preview.title': '屏幕预览',
      'preview.fit': '适应窗口',
      'preview.hint': '点按预览可定位节点',
      'preview.noScreenshot': '当前窗口未提供截图',
      'preview.secure': '可能启用了 FLAG_SECURE，或设备暂时无响应。',
      'preview.imageLoadFailed': '截图加载失败',
      'preview.imageLoadFailedHint': '截图可能已过期或请求被拦截，请重新抓取。',
      'preview.loading': '正在加载截图…',
      'preview.retry': '重新抓取',
      'live.start': '实时镜像',
      'live.stop': '停止实时',
      'live.live': '实时',
      'live.connecting': '正在连接实时镜像…',
      'live.playing': '实时镜像已连接',
      'live.unsupported': '当前环境不支持 WebCodecs H.264 解码，请继续使用快照。',
      'live.failed': '实时镜像连接失败',
      'live.reconnecting': '连接中断，正在重连…',
      'live.timeout': '实时视频没有返回画面，请重试。',
      'mode.inspect': '检查',
      'mode.control': '控制',
      'mode.inspectHint': '移动鼠标查看虚线边界，点击选中控件并定位到语义树。',
      'mode.controlHint': '点击画面=轻触，拖动=滑动；实时镜像下可直接操作手机。',
      'mode.back': '返回',
      'mode.home': '主页',
      'mode.controlError': '控制手机失败',
      'mode.semanticsOverlayHint': '语义树按需抓取；虚线由控件树快速驱动。',
      'live.hint': '实时镜像已连接；检查模式查看边界，控制模式可直接点击操作。',
      'preview.geometryMismatch': '控件树与当前画面尺寸不一致，设备可能正在旋转。已优先使用语义树，避免高亮错位。',
      'preview.selected': '已选 {name}',
      'preview.parent': '父级边界',
      'preview.selectedLegend': '选中',
      'preview.parentLegend': '父级',
      'tree.expand': '展开',
      'tree.collapse': '折叠',
      'welcome.title': '连接 Android 设备',
      'welcome.desc': '使用 USB 或无线调试连接设备。DSH 会通过 Android Studio 同款的 ADB 通道读取当前界面。',
      'welcome.step1': '连接设备',
      'welcome.step1hint': 'USB 连接，或在同一网络下启用无线调试。',
      'welcome.step2': '允许调试',
      'welcome.step2hint': '在设备上点按“允许 USB 调试”，保持屏幕解锁。',
      'welcome.step3': '抓取布局',
      'welcome.step3hint': '点击重新检测，然后刷新当前界面。',
      'welcome.adbFound': 'ADB 可用',
      'welcome.adbMissing': '未找到 ADB',
      'welcome.config': '需要自定义路径时，在插件配置中设置 adbPath。',
      'welcome.noDevice': '尚未检测到设备',
      'welcome.loading': '正在检测设备…',
      'welcome.checking': '正在抓取界面…',
      'error.title': '抓取失败',
      'error.hint': '请检查设备连接与调试授权后重试。',
      'error.details': '技术详情',
      'warning.title': '部分数据不可用',
      'error.adbNotFound.title': '未找到 adb',
      'error.adbNotFound.message': '请安装 Android SDK Platform-Tools，或在插件配置中设置 adbPath。',
      'error.noDevice.title': '没有已连接的设备',
      'error.noDevice.message': '请连接设备，并在设备上允许 USB 调试。',
      'error.deviceNotReady.title': '设备尚未就绪',
      'error.deviceNotReady.message': '请解锁设备、允许调试授权，或重新连接设备。',
      'error.auth.title': '无法访问本地服务',
      'error.auth.message': 'Harness 页面与本地服务的会话已失效，请刷新页面后重试。',
      'error.network.title': '无法连接本地服务',
      'error.network.message': '请确认 Harness 仍在运行。',
      'error.semantics.title': '语义树不可用',
      'error.semantics.message': '设备当前界面未返回无障碍层级，可尝试切换控件树。',
      'error.capture.title': '抓取失败',
      'error.capture.message': 'ADB 命令没有完成，请重试。',
      'node.invisible': '不可见',
      'node.gone': '已移除',
      'node.visible': '可见',
      'node.clickable': '可点击',
      'node.scrollable': '可滚动',
      'common.none': '—',
      'common.yes': '是',
      'common.no': '否',
    }

    const en = {
      'panel.title': 'Layout inspector',
      'app.badge': 'ADB',
      'app.title': 'Layout inspector',
      'app.subtitle': 'Inspect the live hierarchy, view properties, and screenshot of a connected Android device over ADB.',
      'actions.refresh': 'Refresh',
      'actions.retry': 'Retry',
      'actions.auto': 'Auto refresh',
      'actions.detect': 'Detect again',
      'actions.copySelector': 'Copy selector',
      'actions.copied': 'Copied',
      'actions.copyFailed': 'Copy failed',
      'device.label': 'Device',
      'device.select': 'Select a device',
      'device.none': 'No devices detected',
      'device.refresh': 'Refresh devices',
      'device.online': 'Connected',
      'device.unauthorized': 'Unauthorized',
      'device.offline': 'Offline',
      'status.connected': 'Connected',
      'status.capturing': 'Capturing',
      'status.failed': 'Connection issue',
      'status.idle': 'Waiting',
      'status.updated': 'Updated {time}',
      'status.duration': 'Took {seconds}s',
      'meta.android': 'Android {release} · API {sdk}',
      'meta.resolution': '{width} × {height}',
      'meta.density': '{density} dpi',
      'meta.activity': 'Current screen',
      'meta.package': 'Package',
      'meta.adb': 'ADB',
      'tabs.views': 'View tree',
      'tabs.semantics': 'Semantics',
      'tree.title': 'Hierarchy',
      'tree.count': '{count} nodes',
      'tree.search': 'Search class, ID, text, or description',
      'tree.clearSearch': 'Clear search',
      'tree.empty': 'No hierarchy yet',
      'tree.emptyHint': 'Unlock the device, wait for the screen to settle, and refresh.',
      'tree.semanticsLoading': 'Loading semantics…',
      'tree.semanticsEmpty': 'Semantics not loaded yet',
      'tree.loadSemantics': 'Load semantics',
      'tree.reloadSemantics': 'Refresh semantics',
      'tree.noMatch': 'No matching nodes',
      'tree.noMatchHint': 'Try a shorter keyword.',
      'tree.capped': 'Showing the first {count} matching nodes',
      'tree.nativeHint': 'Native View hierarchy from dumpsys',
      'tree.semanticHint': 'Accessibility hierarchy from uiautomator',
      'details.title': 'Node details',
      'details.empty': 'Select a node',
      'details.emptyHint': 'Tap a row or an area in the preview to inspect its class, ID, text, bounds, and state.',
      'details.parent': 'Ancestors',
      'details.attributes': 'Properties',
      'details.selector': 'Selector',
      'fields.type': 'Type',
      'fields.class': 'Class',
      'fields.id': 'Resource ID',
      'fields.text': 'Text',
      'fields.desc': 'Content description',
      'fields.hint': 'Hint',
      'fields.package': 'Package',
      'fields.bounds': 'Bounds',
      'fields.size': 'Size',
      'fields.visible': 'Visible',
      'fields.clickable': 'Clickable',
      'fields.longClickable': 'Long-clickable',
      'fields.scrollable': 'Scrollable',
      'fields.enabled': 'Enabled',
      'fields.focused': 'Focused',
      'fields.selected': 'Selected',
      'fields.checked': 'Checked',
      'fields.password': 'Password',
      'fields.drawingOrder': 'Drawing order',
      'fields.flags': 'Flags',
      'fields.hash': 'Hash',
      'fields.activity': 'Activity',
      'fields.index': 'Index',
      'fields.rotation': 'Rotation',
      'fields.packageName': 'Package',
      'fields.state': 'State',
      'type.view': 'View',
      'type.semantics': 'Semantics',
      'preview.title': 'Screen preview',
      'preview.fit': 'Fit to window',
      'preview.hint': 'Tap the preview to locate a node',
      'preview.noScreenshot': 'No screenshot for this window',
      'preview.secure': 'The app may use FLAG_SECURE, or the device did not respond.',
      'preview.imageLoadFailed': 'Screenshot failed to load',
      'preview.imageLoadFailedHint': 'The screenshot may have expired or the request was blocked. Capture again.',
      'preview.loading': 'Loading screenshot…',
      'preview.retry': 'Capture again',
      'live.start': 'Live mirror',
      'live.stop': 'Stop live',
      'live.live': 'LIVE',
      'live.connecting': 'Connecting live mirror…',
      'live.playing': 'Live mirror connected',
      'live.unsupported': 'This environment does not support WebCodecs H.264 decoding; use snapshot mode.',
      'live.failed': 'Live mirror failed',
      'live.reconnecting': 'Connection lost, reconnecting…',
      'live.timeout': 'The live stream returned no video. Please retry.',
      'mode.inspect': 'Inspect',
      'mode.control': 'Control',
      'mode.inspectHint': 'Move the pointer to preview dashed bounds; click to select a node in the tree.',
      'mode.controlHint': 'Click the preview to tap, drag to swipe. In live mirror this controls the device.',
      'mode.back': 'Back',
      'mode.home': 'Home',
      'mode.controlError': 'Device control failed',
      'mode.semanticsOverlayHint': 'Semantics is captured on demand; dashed bounds are driven by the fast View tree.',
      'live.hint': 'Live mirror connected. Inspect mode shows bounds; control mode lets you tap the device.',
      'preview.geometryMismatch': 'The view tree does not match the current screen size; the device may be rotating. Semantics is preferred to avoid misplaced highlights.',
      'preview.selected': 'Selected {name}',
      'preview.parent': 'Parent bounds',
      'preview.selectedLegend': 'Selected',
      'preview.parentLegend': 'Parent',
      'tree.expand': 'Expand',
      'tree.collapse': 'Collapse',
      'welcome.title': 'Connect an Android device',
      'welcome.desc': 'Connect over USB or wireless debugging. DSH reads the current screen through the same ADB channel Android Studio uses.',
      'welcome.step1': 'Connect',
      'welcome.step1hint': 'Use USB, or enable wireless debugging on the same network.',
      'welcome.step2': 'Allow debugging',
      'welcome.step2hint': 'Tap “Allow USB debugging” on the device and keep it unlocked.',
      'welcome.step3': 'Capture',
      'welcome.step3hint': 'Detect again, then refresh the current screen.',
      'welcome.adbFound': 'ADB available',
      'welcome.adbMissing': 'ADB not found',
      'welcome.config': 'Set adbPath in the plugin configuration when you need a custom location.',
      'welcome.noDevice': 'No device detected yet',
      'welcome.loading': 'Detecting devices…',
      'welcome.checking': 'Capturing the screen…',
      'error.title': 'Capture failed',
      'error.hint': 'Check the device connection and debugging authorization, then retry.',
      'error.details': 'Technical details',
      'warning.title': 'Some data is unavailable',
      'error.adbNotFound.title': 'adb not found',
      'error.adbNotFound.message': 'Install Android SDK Platform-Tools, or set adbPath in the plugin configuration.',
      'error.noDevice.title': 'No device connected',
      'error.noDevice.message': 'Connect a device and allow USB debugging on it.',
      'error.deviceNotReady.title': 'Device is not ready',
      'error.deviceNotReady.message': 'Unlock the device, allow debugging, or reconnect it.',
      'error.auth.title': 'Cannot reach the local service',
      'error.auth.message': 'The Harness page session has expired. Refresh the page and try again.',
      'error.network.title': 'Cannot connect to the local service',
      'error.network.message': 'Make sure Harness is still running.',
      'error.semantics.title': 'Semantics unavailable',
      'error.semantics.message': 'The current screen returned no accessibility hierarchy. Try the view tree.',
      'error.capture.title': 'Capture failed',
      'error.capture.message': 'An ADB command did not finish. Please retry.',
      'node.invisible': 'Invisible',
      'node.gone': 'Gone',
      'node.visible': 'Visible',
      'node.clickable': 'Clickable',
      'node.scrollable': 'Scrollable',
      'common.none': '—',
      'common.yes': 'Yes',
      'common.no': 'No',
    }

    const CSS = `
.ali-page {
  --ali-border: var(--dsw-alias-border-l1);
  --ali-border-strong: var(--dsw-alias-border-l2);
  --ali-brand: var(--dsw-alias-brand-primary);
  --ali-brand-soft: color-mix(in srgb, var(--dsw-alias-brand-primary) 13%, transparent);
  --ali-brand-soft-2: color-mix(in srgb, var(--dsw-alias-brand-primary) 20%, transparent);
  --ali-hover: color-mix(in srgb, var(--dsw-alias-label-primary) 5%, transparent);
  --ali-muted: color-mix(in srgb, var(--dsw-alias-label-secondary) 72%, transparent);
  --ali-surface: var(--dsw-alias-bg-layer-1);
  --ali-surface-2: var(--dsw-alias-bg-layer-2);
  box-sizing: border-box;
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 20px clamp(16px, 2.2vw, 30px) 22px;
  color: var(--dsw-alias-label-primary);
  background: var(--dsw-alias-bg-base);
  font-size: 13px;
  line-height: 1.45;
  overflow: hidden;
}
.ali-page * { box-sizing: border-box; }
.ali-page button, .ali-page select, .ali-page input { font: inherit; }
.ali-page button { -webkit-tap-highlight-color: transparent; }
.ali-header { flex: none; display: flex; align-items: flex-start; justify-content: space-between; flex-wrap: wrap; gap: 12px 20px; }
.ali-brand { display: flex; align-items: flex-start; gap: 12px; min-width: 0; flex: 1 1 420px; }
.ali-appicon {
  width: 40px; height: 40px; flex: none; border-radius: 12px;
  display: inline-flex; align-items: center; justify-content: center;
  color: var(--ali-brand);
  background: linear-gradient(145deg, var(--ali-brand-soft-2), var(--ali-brand-soft));
  border: 1px solid color-mix(in srgb, var(--dsw-alias-brand-primary) 24%, var(--ali-border));
}
.ali-title { margin: 0; display: flex; align-items: center; gap: 8px; font-size: 20px; line-height: 28px; font-weight: 600; letter-spacing: -.012em; }
.ali-titlebadge {
  display: inline-flex; align-items: center; height: 17px; padding: 0 6px;
  border-radius: 999px; border: 1px solid color-mix(in srgb, var(--ali-brand) 28%, var(--ali-border));
  background: var(--ali-brand-soft); color: var(--ali-brand);
  font-size: 9px; font-weight: 700; letter-spacing: .08em;
}
.ali-subtitle { margin: 3px 0 0; max-width: 760px; color: var(--dsw-alias-label-secondary); font-size: 12.5px; line-height: 19px; }
.ali-toolbar { display: flex; align-items: center; justify-content: flex-end; flex-wrap: wrap; gap: 7px; flex: none; }
.ali-selectwrap { position: relative; display: inline-flex; align-items: center; }
.ali-select {
  appearance: none; height: 32px; min-width: 180px; max-width: 270px;
  padding: 0 30px 0 10px; border-radius: 8px; border: 1px solid var(--ali-border);
  background: var(--ali-surface-2); color: var(--dsw-alias-label-primary);
  font-size: 12.5px; cursor: pointer; outline: none;
}
.ali-select:hover { border-color: var(--ali-border-strong); }
.ali-select:focus-visible { border-color: var(--ali-brand); box-shadow: 0 0 0 2px var(--ali-brand-soft); }
.ali-select:disabled { color: var(--ali-muted); cursor: default; }
.ali-selectchevron { position: absolute; right: 8px; color: var(--ali-muted); pointer-events: none; display: inline-flex; }
.ali-button {
  height: 32px; display: inline-flex; align-items: center; justify-content: center; gap: 6px;
  padding: 0 10px; border-radius: 8px; border: 1px solid var(--ali-border);
  background: var(--ali-surface-2); color: var(--dsw-alias-label-primary);
  font-size: 12.5px; white-space: nowrap; cursor: pointer;
}
.ali-button:hover:not(:disabled) { background: var(--ali-hover); border-color: var(--ali-border-strong); }
.ali-button:focus-visible { outline: 2px solid var(--ali-brand); outline-offset: 1px; }
.ali-button:disabled { opacity: .55; cursor: default; }
.ali-button.accent { color: var(--ali-brand); background: var(--ali-brand-soft); border-color: color-mix(in srgb, var(--ali-brand) 28%, var(--ali-border)); }
.ali-button.accent:hover:not(:disabled) { background: var(--ali-brand-soft-2); }
.ali-button.icononly { width: 32px; padding: 0; }
.ali-switch {
  height: 32px; display: inline-flex; align-items: center; gap: 7px;
  padding: 0 9px; border-radius: 8px; border: 1px solid var(--ali-border);
  background: var(--ali-surface-2); color: var(--dsw-alias-label-secondary);
  font-size: 12.5px; white-space: nowrap; cursor: pointer;
}
.ali-switch:hover { background: var(--ali-hover); }
.ali-switch:focus-visible { outline: 2px solid var(--ali-brand); outline-offset: 1px; }
.ali-switch-track {
  position: relative; width: 24px; height: 14px; border-radius: 999px;
  background: color-mix(in srgb, var(--dsw-alias-label-secondary) 30%, transparent);
  transition: background .16s ease;
}
.ali-switch-thumb {
  position: absolute; top: 2px; left: 2px; width: 10px; height: 10px; border-radius: 50%;
  background: var(--dsw-alias-bg-base); box-shadow: 0 1px 2px color-mix(in srgb, #000 30%, transparent);
  transition: transform .16s ease;
}
.ali-switch.on { color: var(--ali-brand); border-color: color-mix(in srgb, var(--ali-brand) 30%, var(--ali-border)); background: var(--ali-brand-soft); }
.ali-switch.on .ali-switch-track { background: var(--ali-brand); }
.ali-switch.on .ali-switch-thumb { transform: translateX(10px); }
.ali-context { flex: none; display: flex; align-items: center; flex-wrap: wrap; gap: 5px 7px; min-height: 21px; color: var(--dsw-alias-label-secondary); font-size: 11.5px; }
.ali-chip {
  display: inline-flex; align-items: center; gap: 5px; max-width: 100%;
  min-height: 21px; padding: 0 7px; border-radius: 6px;
  background: color-mix(in srgb, var(--dsw-alias-label-primary) 4%, transparent);
  color: var(--dsw-alias-label-secondary); white-space: nowrap;
}
.ali-chip strong { color: var(--dsw-alias-label-primary); font-weight: 500; }
.ali-chip .ali-chipmain { overflow: hidden; text-overflow: ellipsis; max-width: 320px; }
.ali-dot { width: 6px; height: 6px; border-radius: 50%; flex: none; background: var(--dsw-alias-state-idle-primary); }
.ali-dot.ok { background: var(--dsw-alias-state-success-primary); box-shadow: 0 0 0 3px color-mix(in srgb, var(--dsw-alias-state-success-primary) 15%, transparent); }
.ali-dot.warn { background: var(--dsw-alias-state-warn-primary); }
.ali-dot.err { background: var(--dsw-alias-state-error-primary); }
.ali-main { flex: 1; min-height: 0; display: grid; grid-template-columns: minmax(270px, .92fr) minmax(320px, 1.35fr) minmax(255px, .88fr); gap: 11px; }
.ali-panel { min-width: 0; min-height: 0; display: flex; flex-direction: column; overflow: hidden; border: 1px solid var(--ali-border); border-radius: 12px; background: var(--ali-surface); }
.ali-panelhead { flex: none; height: 39px; display: flex; align-items: center; gap: 7px; padding: 0 11px; border-bottom: 1px solid var(--ali-border); }
.ali-panelheadicon { color: var(--ali-muted); display: inline-flex; flex: none; }
.ali-paneltitle { font-size: 12px; font-weight: 600; white-space: nowrap; }
.ali-panelmeta { margin-left: auto; color: var(--ali-muted); font-size: 10.5px; white-space: nowrap; font-variant-numeric: tabular-nums; }
.ali-tabs { flex: none; display: flex; gap: 2px; padding: 7px 8px 0; }
.ali-tab {
  display: inline-flex; align-items: center; gap: 5px; height: 27px; padding: 0 8px;
  border: 0; border-radius: 6px; background: transparent; color: var(--dsw-alias-label-secondary);
  font-size: 11.5px; cursor: pointer;
}
.ali-tab:hover { background: var(--ali-hover); color: var(--dsw-alias-label-primary); }
.ali-tab.active { background: var(--ali-brand-soft); color: var(--ali-brand); font-weight: 600; }
.ali-tab:focus-visible { outline: 2px solid var(--ali-brand); outline-offset: 1px; }
.ali-tabcount { color: var(--ali-muted); font-size: 9.5px; font-variant-numeric: tabular-nums; }
.ali-tab.active .ali-tabcount { color: color-mix(in srgb, var(--ali-brand) 72%, transparent); }
.ali-search { flex: none; display: flex; align-items: center; gap: 6px; height: 30px; margin: 8px 8px 5px; padding: 0 8px; border: 1px solid var(--ali-border); border-radius: 7px; background: var(--ali-surface-2); color: var(--ali-muted); }
.ali-search:focus-within { border-color: var(--ali-brand); box-shadow: 0 0 0 2px var(--ali-brand-soft); }
.ali-searchinput { flex: 1; min-width: 0; border: 0; padding: 0; outline: none; background: transparent; color: var(--dsw-alias-label-primary); font-size: 11.5px; }
.ali-searchinput::placeholder { color: var(--ali-muted); }
.ali-searchclear { width: 18px; height: 18px; display: inline-flex; align-items: center; justify-content: center; border: 0; border-radius: 4px; background: transparent; color: var(--ali-muted); cursor: pointer; padding: 0; }
.ali-searchclear:hover { background: var(--ali-hover); color: var(--dsw-alias-label-primary); }
.ali-tree { flex: 1; min-height: 0; overflow: auto; padding: 2px 5px 10px; scrollbar-width: thin; scrollbar-color: var(--dsw-alias-border-l2) transparent; }
.ali-row { display: flex; align-items: center; gap: 3px; min-height: 23px; padding: 0 4px 0 0; border-radius: 5px; cursor: pointer; outline: none; position: relative; }
.ali-row:hover, .ali-row:focus-visible { background: var(--ali-hover); }
.ali-row.selected { background: var(--ali-brand-soft); box-shadow: inset 2px 0 0 var(--ali-brand); }
.ali-row.hiddennode .ali-classtext { opacity: .55; }
.ali-row.hiddennode .ali-textsnippet { opacity: .55; }
.ali-chevron { width: 16px; height: 18px; flex: none; display: inline-flex; align-items: center; justify-content: center; color: var(--ali-muted); border-radius: 4px; }
.ali-chevron.clickable:hover { background: var(--ali-hover); color: var(--dsw-alias-label-primary); }
.ali-chevron.open { transform: rotate(90deg); }
.ali-nodeicon { width: 17px; height: 18px; flex: none; display: inline-flex; align-items: center; justify-content: center; color: var(--ali-muted); }
.ali-row.selected .ali-nodeicon { color: var(--ali-brand); }
.ali-nodelabel { min-width: 0; display: flex; align-items: baseline; gap: 4px; overflow: hidden; flex: 1 1 auto; }
.ali-classtext { color: var(--dsw-alias-label-primary); font-size: 11.5px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; flex: 0 1 auto; max-width: 56%; }
.ali-textsnippet { min-width: 0; color: var(--ali-muted); font-size: 10.5px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; flex: 1 1 auto; }
.ali-textsnippet.primary { color: var(--dsw-alias-label-primary); font-size: 11.5px; flex: 0 1 auto; }
.ali-classtext.secondary { color: var(--ali-muted); font-size: 9.5px; max-width: 38%; margin-left: auto; }
.ali-idtext { min-width: 0; color: var(--ali-muted); font-size: 10px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; max-width: 44%; font-family: ui-monospace, SFMono-Regular, Consolas, monospace; }
.ali-row.selected .ali-classtext { color: var(--ali-brand); }
.ali-clickdot { width: 4px; height: 4px; flex: none; border-radius: 50%; background: var(--ali-brand); opacity: .7; }
.ali-treefoot { flex: none; padding: 6px 10px; border-top: 1px solid var(--ali-border); color: var(--ali-muted); font-size: 10.5px; }
.ali-empty { flex: 1; min-height: 0; display: flex; flex-direction: column; align-items: center; justify-content: center; text-align: center; gap: 6px; padding: 22px 18px; color: var(--ali-muted); }
.ali-emptyicon { color: var(--ali-muted); opacity: .8; margin-bottom: 2px; }
.ali-emptytitle { color: var(--dsw-alias-label-primary); font-size: 12.5px; font-weight: 600; }
.ali-emptytext { max-width: 250px; font-size: 11.5px; line-height: 18px; }
.ali-detailbody { flex: 1; min-height: 0; overflow: auto; padding: 11px; display: flex; flex-direction: column; gap: 10px; scrollbar-width: thin; scrollbar-color: var(--dsw-alias-border-l2) transparent; }
.ali-detailhead { display: flex; align-items: flex-start; gap: 8px; padding-bottom: 9px; border-bottom: 1px solid var(--ali-border); }
.ali-detailglyph { width: 26px; height: 26px; flex: none; display: inline-flex; align-items: center; justify-content: center; border-radius: 7px; background: var(--ali-brand-soft); color: var(--ali-brand); }
.ali-detailclass { min-width: 0; flex: 1; font-size: 12px; font-weight: 600; line-height: 17px; word-break: break-all; }
.ali-detailtype { display: block; margin-top: 1px; color: var(--ali-muted); font-size: 10px; font-weight: 400; }
.ali-copybtn { flex: none; width: 25px; height: 25px; border: 1px solid var(--ali-border); border-radius: 6px; background: transparent; color: var(--ali-muted); display: inline-flex; align-items: center; justify-content: center; cursor: pointer; padding: 0; }
.ali-copybtn:hover { background: var(--ali-hover); color: var(--dsw-alias-label-primary); }
.ali-copybtn.ok { color: var(--dsw-alias-state-success-primary); border-color: color-mix(in srgb, var(--dsw-alias-state-success-primary) 35%, var(--ali-border)); }
.ali-livebtn {
  height: 25px; flex: none; display: inline-flex; align-items: center; gap: 4px;
  padding: 0 7px; border-radius: 6px; border: 1px solid var(--ali-border);
  background: transparent; color: var(--ali-muted); font-size: 10.5px; cursor: pointer;
}
.ali-livebtn:hover { background: var(--ali-hover); color: var(--dsw-alias-label-primary); }
.ali-livebtn:focus-visible { outline: 2px solid var(--ali-brand); outline-offset: 1px; }
.ali-livebtn.active { color: var(--dsw-alias-state-error-primary); border-color: color-mix(in srgb, var(--dsw-alias-state-error-primary) 32%, var(--ali-border)); background: color-mix(in srgb, var(--dsw-alias-state-error-primary) 9%, transparent); }
.ali-livedot { width: 5px; height: 5px; border-radius: 50%; flex: none; background: currentColor; }
.ali-livecanvas { width: 100%; height: 100%; display: block; object-fit: fill; background: var(--dsw-alias-bg-base); }
.ali-liveerror { flex: none; display: flex; align-items: flex-start; gap: 6px; padding: 6px 10px; border-top: 1px solid color-mix(in srgb, var(--dsw-alias-state-error-primary) 28%, var(--ali-border)); color: var(--dsw-alias-state-error-primary); font-size: 10.5px; line-height: 15px; overflow-wrap: anywhere; }
.ali-chain { display: flex; flex-wrap: nowrap; align-items: center; gap: 3px; overflow-x: auto; overflow-y: hidden; white-space: nowrap; padding-bottom: 2px; scrollbar-width: none; }
.ali-chain::-webkit-scrollbar { display: none; }
.ali-chainnode { border: 0; background: transparent; padding: 1px 2px; border-radius: 3px; color: var(--ali-muted); font-size: 10px; cursor: pointer; max-width: 90px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; flex: none; }
.ali-chainnode:hover { background: var(--ali-hover); color: var(--dsw-alias-label-primary); }
.ali-chainnode.current { color: var(--ali-brand); font-weight: 600; }
.ali-chainsep { color: var(--ali-muted); font-size: 9px; opacity: .6; flex: none; }
.ali-chainellipsis { flex: none; color: var(--ali-muted); font-size: 9px; }
.ali-sectionlabel { color: var(--ali-muted); font-size: 9.5px; font-weight: 600; letter-spacing: .06em; text-transform: uppercase; margin-bottom: 5px; }
.ali-dl { display: grid; grid-template-columns: 62px minmax(0, 1fr); gap: 4px 9px; margin: 0; font-size: 10.5px; line-height: 15px; }
.ali-dt { color: var(--ali-muted); }
.ali-dd { margin: 0; min-width: 0; overflow-wrap: anywhere; color: var(--dsw-alias-label-primary); }
.ali-code { display: inline-block; max-width: 100%; padding: 1px 4px; border-radius: 4px; background: var(--ali-surface-2); border: 1px solid var(--ali-border); font-family: ui-monospace, SFMono-Regular, Consolas, monospace; font-size: 9.5px; overflow-wrap: anywhere; }
.ali-flags { display: flex; flex-wrap: wrap; gap: 4px; }
.ali-flag { display: inline-flex; align-items: center; height: 18px; padding: 0 5px; border-radius: 4px; border: 1px solid var(--ali-border); color: var(--ali-muted); font-size: 9px; }
.ali-flag.on { color: var(--ali-brand); border-color: color-mix(in srgb, var(--ali-brand) 24%, var(--ali-border)); background: var(--ali-brand-soft); }
.ali-selectorbox { display: flex; align-items: flex-start; gap: 6px; padding: 6px; border: 1px solid var(--ali-border); border-radius: 6px; background: var(--ali-surface-2); }
.ali-selectortext { flex: 1; min-width: 0; color: var(--dsw-alias-label-primary); font-family: ui-monospace, SFMono-Regular, Consolas, monospace; font-size: 9.5px; line-height: 14px; overflow-wrap: anywhere; }
.ali-previewbody {
  flex: 1; min-height: 0; position: relative; display: flex; align-items: center; justify-content: center; overflow: hidden; padding: 14px;
  background-image: radial-gradient(circle at 1px 1px, color-mix(in srgb, var(--dsw-alias-label-primary) 7%, transparent) 1px, transparent 1.2px);
  background-size: 13px 13px;
  background-color: var(--ali-surface-2);
}
.ali-device {
  position: relative; flex: none; overflow: hidden; border-radius: 7px;
  background: var(--dsw-alias-bg-base);
  border: 1px solid var(--ali-border-strong);
  box-shadow: var(--dsw-elevation-panel, 0 12px 34px color-mix(in srgb, #000 26%, transparent));
  cursor: crosshair;
  user-select: none;
}
.ali-device img { width: 100%; height: 100%; display: block; object-fit: fill; user-select: none; -webkit-user-drag: none; }
.ali-outline { position: absolute; border: 1.5px solid var(--ali-brand); background: color-mix(in srgb, var(--dsw-alias-brand-primary) 10%, transparent); pointer-events: none; box-shadow: 0 0 0 1px color-mix(in srgb, var(--dsw-alias-bg-base) 65%, transparent) inset; transition: left .2s linear, top .2s linear, width .2s linear, height .2s linear; }
.ali-outline.parent { border: 1px dashed color-mix(in srgb, var(--dsw-alias-brand-primary) 52%, transparent); background: transparent; box-shadow: none; }
.ali-outline.all { border: 1px dashed color-mix(in srgb, var(--dsw-alias-brand-primary) 24%, transparent); background: transparent; box-shadow: none; }
.ali-outline.hover { border: 1.5px solid var(--dsw-alias-state-warn-primary); background: color-mix(in srgb, var(--dsw-alias-state-warn-primary) 9%, transparent); box-shadow: none; }
.ali-tapmark { position: absolute; width: 16px; height: 16px; margin: -8px 0 0 -8px; border-radius: 50%; border: 2px solid var(--dsw-alias-brand-primary); background: color-mix(in srgb, var(--dsw-alias-brand-primary) 22%, transparent); pointer-events: none; animation: ali-tap .55s ease-out forwards; }
@keyframes ali-tap { from { transform: scale(.5); opacity: .9; } to { transform: scale(2.4); opacity: 0; } }
.ali-modes { display: inline-flex; flex: none; height: 25px; border: 1px solid var(--ali-border); border-radius: 6px; overflow: hidden; }
.ali-modebtn { border: 0; background: transparent; color: var(--ali-muted); padding: 0 7px; font-size: 10.5px; cursor: pointer; }
.ali-modebtn + .ali-modebtn { border-left: 1px solid var(--ali-border); }
.ali-modebtn:hover { background: var(--ali-hover); color: var(--dsw-alias-label-primary); }
.ali-modebtn.active { color: var(--ali-brand); background: var(--ali-brand-soft); font-weight: 600; }
.ali-modebtn:focus-visible { outline: 2px solid var(--ali-brand); outline-offset: -2px; }
.ali-controlbuttons { display: inline-flex; align-items: center; gap: 4px; flex: none; }
.ali-controlbtn { height: 23px; padding: 0 7px; border-radius: 5px; border: 1px solid var(--ali-border); background: transparent; color: var(--ali-muted); font-size: 10px; cursor: pointer; }
.ali-controlbtn:hover { background: var(--ali-hover); color: var(--dsw-alias-label-primary); }
.ali-noshot { width: 100%; height: 100%; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 6px; padding: 18px; text-align: center; color: var(--ali-muted); background: linear-gradient(160deg, var(--ali-surface-2), var(--ali-surface)); }
.ali-noshottitle { color: var(--dsw-alias-label-secondary); font-size: 11.5px; font-weight: 600; }
.ali-noshottext { max-width: 210px; font-size: 10.5px; line-height: 16px; }
.ali-previewfoot { flex: none; min-height: 34px; display: flex; align-items: center; justify-content: space-between; gap: 8px; padding: 6px 10px; border-top: 1px solid var(--ali-border); color: var(--ali-muted); font-size: 10.5px; }
.ali-previewinfo { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.ali-previewinfo strong { color: var(--dsw-alias-label-primary); font-weight: 500; }
.ali-legend { display: inline-flex; align-items: center; gap: 9px; flex: none; }
.ali-legenditem { display: inline-flex; align-items: center; gap: 4px; white-space: nowrap; }
.ali-swatch { width: 12px; height: 8px; border: 1.5px solid var(--ali-brand); border-radius: 1px; background: color-mix(in srgb, var(--dsw-alias-brand-primary) 10%, transparent); }
.ali-swatch.dashed { border-style: dashed; border-color: color-mix(in srgb, var(--dsw-alias-brand-primary) 52%, transparent); background: transparent; }
.ali-warning { flex: none; display: flex; align-items: flex-start; gap: 8px; padding: 8px 10px; border: 1px solid color-mix(in srgb, var(--dsw-alias-state-warn-primary) 30%, var(--ali-border)); border-radius: 8px; background: color-mix(in srgb, var(--dsw-alias-state-warn-primary) 9%, transparent); color: var(--dsw-alias-label-secondary); font-size: 11px; }
.ali-warning strong { color: var(--dsw-alias-state-warn-primary); font-weight: 600; }
.ali-warning .ali-warningmsg { min-width: 0; overflow-wrap: anywhere; }
.ali-welcome { flex: 1; min-height: 0; display: flex; align-items: center; justify-content: center; padding: 12px; overflow: auto; }
.ali-welcomecard { width: min(860px, 100%); display: grid; grid-template-columns: 210px minmax(0, 1fr); gap: 26px; align-items: center; padding: 26px; border: 1px solid var(--ali-border); border-radius: 16px; background: var(--ali-surface); }
.ali-welcomeart { display: flex; justify-content: center; align-items: center; min-height: 210px; }
.ali-welcomebody { min-width: 0; }
.ali-welcometitle { margin: 0; font-size: 18px; line-height: 25px; font-weight: 600; }
.ali-welcomedesc { margin: 5px 0 16px; color: var(--dsw-alias-label-secondary); font-size: 12px; line-height: 19px; max-width: 520px; }
.ali-steps { display: flex; flex-direction: column; gap: 9px; }
.ali-step { display: flex; gap: 9px; align-items: flex-start; }
.ali-stepnum { width: 19px; height: 19px; flex: none; display: inline-flex; align-items: center; justify-content: center; border-radius: 50%; background: var(--ali-brand-soft); color: var(--ali-brand); font-size: 9.5px; font-weight: 700; }
.ali-steptitle { font-size: 11.5px; font-weight: 600; line-height: 19px; }
.ali-stephint { color: var(--ali-muted); font-size: 10.5px; line-height: 16px; }
.ali-welcomefoot { display: flex; flex-direction: column; gap: 8px; margin-top: 17px; }
.ali-pathrow { display: flex; align-items: center; flex-wrap: wrap; gap: 6px; color: var(--ali-muted); font-size: 10.5px; }
.ali-path { max-width: 100%; overflow-wrap: anywhere; padding: 2px 5px; border-radius: 4px; border: 1px solid var(--ali-border); background: var(--ali-surface-2); font-family: ui-monospace, SFMono-Regular, Consolas, monospace; font-size: 9.5px; }
.ali-path.ok { color: var(--dsw-alias-state-success-primary); border-color: color-mix(in srgb, var(--dsw-alias-state-success-primary) 28%, var(--ali-border)); }
.ali-path.err { color: var(--dsw-alias-state-error-primary); border-color: color-mix(in srgb, var(--dsw-alias-state-error-primary) 28%, var(--ali-border)); }
.ali-devices { display: flex; flex-direction: column; gap: 5px; margin-top: 10px; }
.ali-deviceitem { display: flex; align-items: center; gap: 6px; color: var(--ali-muted); font-size: 10.5px; }
.ali-deviceitem strong { color: var(--dsw-alias-label-primary); font-weight: 500; }
.ali-errorcard { width: min(680px, 100%); padding: 24px; border: 1px solid color-mix(in srgb, var(--dsw-alias-state-error-primary) 28%, var(--ali-border)); border-radius: 14px; background: var(--ali-surface); }
.ali-errorhead { display: flex; align-items: center; gap: 9px; color: var(--dsw-alias-state-error-primary); font-size: 15px; font-weight: 600; }
.ali-errormessage { margin: 8px 0 0; color: var(--dsw-alias-label-secondary); font-size: 12px; line-height: 19px; overflow-wrap: anywhere; }
.ali-errorcode { display: inline-block; margin-top: 9px; color: var(--ali-muted); font-family: ui-monospace, SFMono-Regular, Consolas, monospace; font-size: 9.5px; }
.ali-erroractions { display: flex; flex-wrap: wrap; gap: 7px; margin-top: 15px; }
.ali-techdetails { color: var(--ali-muted); font-size: 10.5px; margin-top: 13px; }
.ali-techdetails summary { cursor: pointer; user-select: none; }
.ali-techdetails pre { margin: 7px 0 0; max-height: 180px; overflow: auto; white-space: pre-wrap; overflow-wrap: anywhere; padding: 8px; border: 1px solid var(--ali-border); border-radius: 6px; background: var(--ali-surface-2); color: var(--dsw-alias-label-secondary); font-size: 9.5px; line-height: 14px; }
.ali-skeleton { width: 100%; height: 100%; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 10px; color: var(--ali-muted); font-size: 11.5px; }
.ali-spinner { width: 18px; height: 18px; border-radius: 50%; border: 2px solid color-mix(in srgb, var(--ali-brand) 22%, transparent); border-top-color: var(--ali-brand); animation: ali-spin .8s linear infinite; }
.ali-spinner.small { width: 12px; height: 12px; border-width: 1.5px; }
@keyframes ali-spin { to { transform: rotate(360deg); } }
.ali-toast { flex: none; align-self: flex-end; margin-top: -4px; color: var(--dsw-alias-state-success-primary); font-size: 10.5px; }
.ali-sr { position: absolute; width: 1px; height: 1px; overflow: hidden; clip: rect(0 0 0 0); white-space: nowrap; }
@media (max-width: 1240px) {
  .ali-main { grid-template-columns: minmax(250px, .9fr) minmax(300px, 1.1fr); grid-template-rows: minmax(0, 1fr) minmax(190px, .58fr); }
  .ali-details { grid-column: 1 / -1; }
}
@media (max-width: 840px) {
  .ali-page { padding: 14px; overflow: auto; }
  .ali-header { flex-direction: column; }
  .ali-toolbar { justify-content: flex-start; }
  .ali-main { flex: none; grid-template-columns: 1fr; grid-template-rows: 360px 430px 300px; }
  .ali-details { grid-column: auto; }
  .ali-welcomecard { grid-template-columns: 1fr; gap: 8px; padding: 20px; }
  .ali-welcomeart { min-height: 120px; }
}
@media (prefers-reduced-motion: reduce) {
  .ali-spinner { animation-duration: 2s; }
  .ali-switch-track, .ali-switch-thumb { transition: none; }
}
`

    function Svg({ size = 16, children, className, ...rest }) {
      return h('svg', {
        width: size,
        height: size,
        viewBox: '0 0 24 24',
        fill: 'none',
        stroke: 'currentColor',
        strokeWidth: 1.8,
        strokeLinecap: 'round',
        strokeLinejoin: 'round',
        'aria-hidden': 'true',
        focusable: 'false',
        className,
        ...rest,
      }, children)
    }

    function IconInspector({ size = 18 }) {
      return h(Svg, { size }, [
        h('rect', { key: 'phone', x: 6, y: 2.5, width: 12, height: 19, rx: 2.6 }),
        h('path', { key: 'a', d: 'M9 6.5h4' }),
        h('path', { key: 'b', d: 'M9 10h6M9 13.5h4.5' }),
        h('circle', { key: 'c', cx: 9, cy: 17.2, r: 0.7, fill: 'currentColor', stroke: 'none' }),
      ])
    }
    function IconRefresh({ size = 14 }) {
      return h(Svg, { size }, [
        h('path', { key: 'a', d: 'M20 11a8 8 0 1 0-2.1 5.5' }),
        h('path', { key: 'b', d: 'M20 4v7h-7' }),
      ])
    }
    function IconChevron({ size = 12 }) {
      return h(Svg, { size, strokeWidth: 2 }, h('path', { d: 'm9 18 6-6-6-6' }))
    }
    function IconSearch({ size = 13 }) {
      return h(Svg, { size }, [
        h('circle', { key: 'a', cx: 10.5, cy: 10.5, r: 6.2 }),
        h('path', { key: 'b', d: 'm15 15 4.5 4.5' }),
      ])
    }
    function IconCopy({ size = 13 }) {
      return h(Svg, { size }, [
        h('rect', { key: 'a', x: 8, y: 8, width: 11, height: 12, rx: 2 }),
        h('path', { key: 'b', d: 'M16 8V5a1 1 0 0 0-1-1H5a1 1 0 0 0-1 1v11a1 1 0 0 0 1 1h3' }),
      ])
    }
    function IconCheck({ size = 13 }) {
      return h(Svg, { size, strokeWidth: 2.2 }, h('path', { d: 'm5 12.5 4.2 4.2L19 7' }))
    }
    function IconWarning({ size = 15 }) {
      return h(Svg, { size }, [
        h('path', { key: 'a', d: 'M12 3.5 21 20H3L12 3.5Z' }),
        h('path', { key: 'b', d: 'M12 9v4.5' }),
        h('circle', { key: 'c', cx: 12, cy: 17, r: 0.8, fill: 'currentColor', stroke: 'none' }),
      ])
    }
    function IconLayers({ size = 15 }) {
      return h(Svg, { size }, [
        h('path', { key: 'a', d: 'm12 3 9 5-9 5-9-5 9-5Z' }),
        h('path', { key: 'b', d: 'm3 12 9 5 9-5' }),
        h('path', { key: 'c', d: 'm3 16 9 5 9-5' }),
      ])
    }
    function IconTree({ size = 14 }) {
      return h(Svg, { size }, [
        h('rect', { key: 'a', x: 3, y: 3, width: 6, height: 5, rx: 1 }),
        h('rect', { key: 'b', x: 3, y: 16, width: 6, height: 5, rx: 1 }),
        h('rect', { key: 'c', x: 15, y: 8, width: 6, height: 8, rx: 1 }),
        h('path', { key: 'd', d: 'M9 5.5h3a2 2 0 0 1 2 2V8M9 18.5h3a2 2 0 0 1 2-2V16' }),
      ])
    }
    function IconBox({ size = 14 }) {
      return h(Svg, { size }, h('rect', { x: 4, y: 4, width: 16, height: 16, rx: 2 }))
    }
    function IconText({ size = 14 }) {
      return h(Svg, { size }, [
        h('path', { key: 'a', d: 'M5 6h14' }),
        h('path', { key: 'b', d: 'M12 6v13' }),
        h('path', { key: 'c', d: 'M8.5 19h7' }),
      ])
    }
    function IconImage({ size = 14 }) {
      return h(Svg, { size }, [
        h('rect', { key: 'a', x: 3, y: 4, width: 18, height: 16, rx: 2 }),
        h('circle', { key: 'b', cx: 8.5, cy: 9.5, r: 1.2 }),
        h('path', { key: 'c', d: 'm4 17 4.5-4.5L12 16l2.5-2.5L20 19' }),
      ])
    }
    function IconList({ size = 14 }) {
      return h(Svg, { size }, [
        h('path', { key: 'a', d: 'M9 6h11M9 12h11M9 18h11' }),
        h('circle', { key: 'b', cx: 4.5, cy: 6, r: 1, fill: 'currentColor', stroke: 'none' }),
        h('circle', { key: 'c', cx: 4.5, cy: 12, r: 1, fill: 'currentColor', stroke: 'none' }),
        h('circle', { key: 'd', cx: 4.5, cy: 18, r: 1, fill: 'currentColor', stroke: 'none' }),
      ])
    }
    function IconPhone({ size = 14 }) {
      return h(Svg, { size }, [
        h('rect', { key: 'a', x: 7, y: 2.5, width: 10, height: 19, rx: 2 }),
        h('path', { key: 'b', d: 'M11 5.5h2' }),
      ])
    }
    function IconVideo({ size = 13 }) {
      return h(Svg, { size }, [
        h('rect', { key: 'a', x: 3, y: 6, width: 12, height: 12, rx: 2 }),
        h('path', { key: 'b', d: 'm15 10 6-3v10l-6-3' }),
      ])
    }
    function IconClose({ size = 11 }) {
      return h(Svg, { size, strokeWidth: 2 }, h('path', { d: 'M6 6l12 12M18 6 6 18' }))
    }
    function IconWifi({ size = 14 }) {
      return h(Svg, { size }, [
        h('path', { key: 'a', d: 'M3.5 9.5a13 13 0 0 1 17 0' }),
        h('path', { key: 'b', d: 'M6.5 13a8 8 0 0 1 11 0' }),
        h('path', { key: 'c', d: 'M9.5 16.5a4 4 0 0 1 5 0' }),
        h('circle', { key: 'd', cx: 12, cy: 20, r: 0.9, fill: 'currentColor', stroke: 'none' }),
      ])
    }

    function nodeGlyph(node) {
      const cls = String(node.className || '')
      if (/TextView|Text|Button|EditText|CompoundButton/i.test(cls)) return IconText
      if (/ImageView|Image|Icon/i.test(cls)) return IconImage
      if (/RecyclerView|ScrollView|ListView|ViewPager|AdapterView/i.test(cls)) return IconList
      if (/Compose|AndroidComposeView/i.test(cls)) return IconLayers
      return IconBox
    }

    function nodeInlineText(node) {
      const text = node.text || node.desc || node.hint || ''
      return typeof text === 'string' ? text.replace(/\s+/g, ' ').trim() : ''
    }

    function nodeSearchText(node) {
      return [node.className, node.shortClass, node.resourceId, node.idShort, node.text, node.desc, node.hint, node.package]
        .filter((part) => typeof part === 'string' && part.length > 0)
        .join(' ')
        .toLowerCase()
    }

    function defaultExpanded(root) {
      const next = new Set()
      if (root) next.add(root.id)
      return next
    }

    function buildRows(root, expanded, query) {
      if (!root) return { rows: [], capped: false }
      const term = query.trim().toLowerCase()
      const memo = new Map()
      const includeMemo = new Map()
      const matches = (node) => {
        if (term.length === 0) return true
        let value = memo.get(node)
        if (value === undefined) {
          value = nodeSearchText(node).includes(term)
          memo.set(node, value)
        }
        return value
      }
      const includes = (node) => {
        if (term.length === 0) return true
        if (matches(node)) return true
        let value = includeMemo.get(node)
        if (value === undefined) {
          value = (node.children || []).some((child) => includes(child))
          includeMemo.set(node, value)
        }
        return value
      }
      const rows = []
      let capped = false
      const walk = (node, depth) => {
        if (!includes(node)) return
        if (rows.length >= MAX_TREE_ROWS) {
          capped = true
          return
        }
        rows.push({ node, depth })
        const open = term.length > 0 || expanded.has(node.id)
        if (open) {
          for (const child of node.children || []) {
            if (rows.length >= MAX_TREE_ROWS) {
              capped = true
              return
            }
            walk(child, depth + 1)
          }
        }
      }
      walk(root, 0)
      return { rows, capped }
    }

    function buildIndex(root) {
      const byId = new Map()
      const parent = new Map()
      const depth = new Map()
      if (!root) return { byId, parent, depth }
      const walk = (node, parentId, level) => {
        byId.set(node.id, node)
        depth.set(node.id, level)
        if (parentId !== undefined) parent.set(node.id, parentId)
        for (const child of node.children || []) walk(child, node.id, level + 1)
      }
      walk(root, undefined, 0)
      return { byId, parent, depth }
    }

    function treeSignature(root) {
      if (!root) return ''
      const parts = []
      const walk = (node) => {
        const bounds = node.bounds
        parts.push(`${node.id}:${node.className}:${bounds?.left},${bounds?.top},${bounds?.right},${bounds?.bottom}:${node.text || node.desc || ''}`)
        for (const child of node.children || []) walk(child)
      }
      walk(root)
      return parts.join('|')
    }

    function chainOf(id, parent) {
      const chain = []
      let current = id
      const seen = new Set()
      while (typeof current === 'string' && !seen.has(current)) {
        seen.add(current)
        chain.unshift(current)
        current = parent.get(current)
      }
      return chain
    }

    function hitTest(root, x, y) {
      if (!root) return null
      let best = null
      let bestArea = Infinity
      let bestDepth = -1
      const walk = (node, depth) => {
        const bounds = node.bounds
        if (node.visible === false || !bounds || bounds.width <= 0 || bounds.height <= 0) return
        if (x < bounds.left || x > bounds.right || y < bounds.top || y > bounds.bottom) return
        const area = bounds.width * bounds.height
        if (area < bestArea || (area === bestArea && depth > bestDepth)) {
          best = node
          bestArea = area
          bestDepth = depth
        }
        for (const child of node.children || []) walk(child, depth + 1)
      }
      walk(root, 0)
      return best
    }

    function findStartCode(bytes, from) {
      for (let index = from; index + 3 < bytes.length; index += 1) {
        if (bytes[index] !== 0 || bytes[index + 1] !== 0) continue
        if (bytes[index + 2] === 1) return { index, length: 3 }
        if (bytes[index + 2] === 0 && bytes[index + 3] === 1) return { index, length: 4 }
      }
      return null
    }

    function appendBytes(left, right) {
      if (left.length === 0) return right
      const merged = new Uint8Array(left.length + right.length)
      merged.set(left, 0)
      merged.set(right, left.length)
      return merged
    }

    function buildAvcConfig(sps, pps) {
      if (!sps || !pps || sps.length < 4 || pps.length === 0) return null
      const description = new Uint8Array(11 + sps.length + pps.length)
      description[0] = 1
      description[1] = sps[1]
      description[2] = sps[2]
      description[3] = sps[3]
      description[4] = 0xff
      description[5] = 0xe1
      description[6] = (sps.length >> 8) & 0xff
      description[7] = sps.length & 0xff
      description.set(sps, 8)
      let offset = 8 + sps.length
      description[offset] = 1
      description[offset + 1] = (pps.length >> 8) & 0xff
      description[offset + 2] = pps.length & 0xff
      description.set(pps, offset + 3)
      const hex = (value) => value.toString(16).padStart(2, '0')
      return {
        codec: `avc1.${hex(sps[1])}${hex(sps[2])}${hex(sps[3])}`,
        description,
      }
    }

    /**
     * Parse a low-latency Annex B H.264 stream into access units.
     * `screenrecord` emits SPS/PPS and one slice per frame, so a new VCL NAL
     * after an existing VCL marks the next access unit.
     */
    class H264AccessUnitParser {
      constructor(onConfig, onFrame) {
        this.onConfig = onConfig
        this.onFrame = onFrame
        this.buffer = new Uint8Array(0)
        this.sps = null
        this.pps = null
        this.configDirty = true
        this.current = { nals: [], hasVcl: false, key: false }
        this.timestamp = 0
      }

      push(chunk) {
        this.buffer = appendBytes(this.buffer, chunk)
        this.parse(false)
      }

      flush() {
        this.parse(true)
        this.flushAccessUnit()
      }

      parse(final) {
        let bytes = this.buffer
        while (bytes.length > 0) {
          const first = findStartCode(bytes, 0)
          if (first === null) {
            this.buffer = final ? new Uint8Array(0) : bytes.slice(Math.max(0, bytes.length - 3))
            return
          }
          if (first.index > 0) bytes = bytes.slice(first.index)
          const second = findStartCode(bytes, first.length)
          if (second === null) {
            if (!final) {
              this.buffer = bytes
              return
            }
            this.processNal(bytes.slice(first.length))
            this.buffer = new Uint8Array(0)
            return
          }
          this.processNal(bytes.slice(first.length, second.index))
          bytes = bytes.slice(second.index)
        }
        this.buffer = bytes
      }

      processNal(nal) {
        if (nal.length === 0) return
        const type = nal[0] & 0x1f
        if (type === 7 || type === 8) {
          this.flushAccessUnit()
          if (type === 7) this.sps = nal.slice()
          else this.pps = nal.slice()
          this.configDirty = true
          return
        }
        if (type === 9) {
          this.flushAccessUnit()
          return
        }
        if (type !== 1 && type !== 5) return
        if (this.current.hasVcl) this.flushAccessUnit()
        if (this.configDirty && this.sps && this.pps) {
          const config = buildAvcConfig(this.sps, this.pps)
          if (config) this.onConfig(config)
          this.configDirty = false
        }
        this.current.nals.push(nal)
        this.current.hasVcl = true
        if (type === 5) this.current.key = true
      }

      flushAccessUnit() {
        if (!this.current.hasVcl || this.current.nals.length === 0) return
        if (this.configDirty && this.sps && this.pps) {
          const config = buildAvcConfig(this.sps, this.pps)
          if (config) this.onConfig(config)
          this.configDirty = false
        }
        let length = 0
        for (const nal of this.current.nals) length += 4 + nal.length
        const data = new Uint8Array(length)
        let offset = 0
        for (const nal of this.current.nals) {
          data[offset] = (nal.length >>> 24) & 0xff
          data[offset + 1] = (nal.length >>> 16) & 0xff
          data[offset + 2] = (nal.length >>> 8) & 0xff
          data[offset + 3] = nal.length & 0xff
          data.set(nal, offset + 4)
          offset += 4 + nal.length
        }
        this.timestamp += 16_667
        this.onFrame({ data, key: this.current.key, timestamp: this.timestamp })
        this.current = { nals: [], hasVcl: false, key: false }
      }
    }

    function outlineStyle(node, screen) {
      if (!node || !node.bounds || !screen || screen.width <= 0 || screen.height <= 0) return null
      const bounds = node.bounds
      return {
        left: `${(bounds.left / screen.width) * 100}%`,
        top: `${(bounds.top / screen.height) * 100}%`,
        width: `${(bounds.width / screen.width) * 100}%`,
        height: `${(bounds.height / screen.height) * 100}%`,
      }
    }

    function geometryMismatch(root, screen) {
      if (!root?.bounds || !screen || screen.width <= 0 || screen.height <= 0) return false
      const treeAspect = root.bounds.width / root.bounds.height
      const screenAspect = screen.width / screen.height
      if (!Number.isFinite(treeAspect) || !Number.isFinite(screenAspect) || treeAspect <= 0 || screenAspect <= 0) return false
      return Math.abs(Math.log(treeAspect / screenAspect)) > 0.25
    }

    function collectOutlines(root, screen, max = 360) {
      if (!root || !screen || screen.width <= 0 || screen.height <= 0) return []
      const outlines = []
      const walk = (node) => {
        if (outlines.length >= max) return
        if (node.visible !== false && node.bounds && node.bounds.width > 0 && node.bounds.height > 0) {
          const style = outlineStyle(node, screen)
          if (style) outlines.push({ id: node.id, style })
        }
        for (const child of node.children || []) walk(child)
      }
      walk(root)
      return outlines
    }

    function selectorFor(node) {
      const quote = (value) => String(value).replace(/\\/g, '\\\\').replace(/"/g, '\\"')
      if (node.resourceId) return `new UiSelector().resourceId("${quote(node.resourceId)}")`
      if (node.text) return `new UiSelector().text("${quote(node.text)}")`
      if (node.desc) return `new UiSelector().description("${quote(node.desc)}")`
      return `new UiSelector().className("${quote(node.className)}").instance(${node.index || 0})`
    }

    function fieldValue(value, t) {
      if (value === undefined || value === null || value === '') return t('common.none')
      if (typeof value === 'boolean') return value ? t('common.yes') : t('common.no')
      if (typeof value === 'object') return JSON.stringify(value)
      return String(value)
    }

    function errorKey(code) {
      if (code === 'ADB_NOT_FOUND') return 'adbNotFound'
      if (code === 'NO_DEVICE') return 'noDevice'
      if (code === 'DEVICE_NOT_READY') return 'deviceNotReady'
      if (code === 'EMPTY_SEMANTICS') return 'semantics'
      if (code === 'ADB_COMMAND_FAILED') return 'capture'
      if (code === 'AUTH' || code === 'HTTP_401' || code === 'HTTP_403') return 'auth'
      if (code === 'NETWORK') return 'network'
      return 'capture'
    }

    function errorCopy(error, t) {
      const suffix = errorKey(error?.code)
      return {
        title: t(`error.${suffix}.title`),
        message: t(`error.${suffix}.message`),
        raw: error?.message,
      }
    }

    function formatCount(value) {
      try {
        return new Intl.NumberFormat().format(value)
      } catch {
        return String(value)
      }
    }

    function mergeWarnings(left, right) {
      const seen = new Set()
      const merged = []
      for (const warning of [...(left ?? []), ...(right ?? [])]) {
        if (!warning) continue
        const key = `${warning.code ?? ''}:${warning.message ?? ''}`
        if (seen.has(key)) continue
        seen.add(key)
        merged.push(warning)
      }
      return merged
    }

    function formatClock(iso) {
      if (typeof iso !== 'string' || iso.length === 0) return ''
      try {
        return new Date(iso).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' })
      } catch {
        return ''
      }
    }

    function deviceStateLabel(device, t) {
      if (device.online) return t('device.online')
      if (device.state === 'unauthorized') return t('device.unauthorized')
      if (device.state === 'offline') return t('device.offline')
      return device.state
    }

    function readStored(key) {
      try {
        return window.localStorage.getItem(key)
      } catch {
        return null
      }
    }

    function writeStored(key, value) {
      try {
        window.localStorage.setItem(key, value)
      } catch {
        /* A private browser context may refuse storage; the panel still works. */
      }
    }

    async function fetchJson(url, options) {
      let response
      try {
        response = await fetch(url, {
          cache: 'no-store',
          headers: { accept: 'application/json' },
          ...options,
        })
      } catch (error) {
        if (error?.name === 'AbortError') throw error
        const failure = new Error(error?.message || 'Network error')
        failure.code = 'NETWORK'
        throw failure
      }
      let payload = null
      try {
        payload = await response.json()
      } catch {
        payload = null
      }
      if (!response.ok) {
        const failure = new Error(payload?.error?.message || `HTTP ${response.status}`)
        failure.code = payload?.error?.code || `HTTP_${response.status}`
        failure.hint = payload?.error?.hint
        failure.details = payload?.error?.details
        throw failure
      }
      return payload
    }

    function useElementSize(ref) {
      const [size, setSize] = React.useState({ width: 0, height: 0 })
      React.useLayoutEffect(() => {
        const element = ref.current
        if (!element) return undefined
        const measure = () => {
          const width = element.clientWidth
          const height = element.clientHeight
          setSize((previous) => previous.width === width && previous.height === height ? previous : { width, height })
        }
        measure()
        if (typeof ResizeObserver === 'undefined') {
          window.addEventListener('resize', measure)
          return () => window.removeEventListener('resize', measure)
        }
        const observer = new ResizeObserver(measure)
        observer.observe(element)
        return () => observer.disconnect()
      }, [ref])
      return size
    }

    function PhoneArt() {
      return h('svg', {
        width: 174,
        height: 208,
        viewBox: '0 0 174 208',
        fill: 'none',
        'aria-hidden': 'true',
        style: { maxWidth: '100%', height: 'auto' },
      }, [
        h('rect', { key: 'glow', x: 22, y: 14, width: 130, height: 180, rx: 22, fill: 'var(--ali-brand-soft)', stroke: 'none' }),
        h('rect', { key: 'phone', x: 43, y: 6, width: 88, height: 180, rx: 16, fill: 'var(--ali-surface-2)', stroke: 'var(--ali-border-strong)', strokeWidth: 1.5 }),
        h('rect', { key: 'screen', x: 50, y: 20, width: 74, height: 144, rx: 8, fill: 'var(--dsw-alias-bg-base)', stroke: 'var(--ali-border)', strokeWidth: 1 }),
        h('path', { key: 'bar', d: 'M58 31h20', stroke: 'var(--ali-brand)', strokeWidth: 3, strokeLinecap: 'round' }),
        h('rect', { key: 'n1', x: 58, y: 44, width: 58, height: 15, rx: 4, fill: 'var(--ali-brand-soft)', stroke: 'var(--ali-brand)', strokeWidth: 1 }),
        h('rect', { key: 'n2', x: 64, y: 67, width: 46, height: 13, rx: 4, fill: 'transparent', stroke: 'var(--ali-border-strong)', strokeWidth: 1 }),
        h('rect', { key: 'n3', x: 64, y: 88, width: 30, height: 11, rx: 3, fill: 'transparent', stroke: 'var(--ali-border)', strokeWidth: 1 }),
        h('rect', { key: 'n4', x: 64, y: 108, width: 44, height: 24, rx: 4, fill: 'transparent', stroke: 'var(--ali-border)', strokeWidth: 1 }),
        h('path', { key: 'scan1', d: 'M40 32V21a4 4 0 0 1 4-4h11', stroke: 'var(--ali-brand)', strokeWidth: 2, strokeLinecap: 'round' }),
        h('path', { key: 'scan2', d: 'M134 32V21a4 4 0 0 0-4-4h-11', stroke: 'var(--ali-brand)', strokeWidth: 2, strokeLinecap: 'round' }),
        h('circle', { key: 'dot1', cx: 64, cy: 50, r: 2.2, fill: 'var(--ali-brand)', stroke: 'none' }),
        h('circle', { key: 'dot2', cx: 69, cy: 73, r: 1.7, fill: 'var(--ali-border-strong)', stroke: 'none' }),
        h('path', { key: 'line1', d: 'M74 73h30', stroke: 'var(--ali-border)', strokeWidth: 1.5, strokeLinecap: 'round' }),
        h('path', { key: 'line2', d: 'M74 94h18', stroke: 'var(--ali-border)', strokeWidth: 1.5, strokeLinecap: 'round' }),
        h('path', { key: 'line3', d: 'M74 114h24M74 123h18', stroke: 'var(--ali-border)', strokeWidth: 1.5, strokeLinecap: 'round' }),
        h('rect', { key: 'home', x: 76, y: 172, width: 22, height: 3, rx: 1.5, fill: 'var(--ali-border-strong)', stroke: 'none' }),
      ])
    }

    function StatusPill({ capturing, error, hasSnapshot, t }) {
      const state = capturing ? 'capturing' : error && !hasSnapshot ? 'failed' : hasSnapshot ? 'connected' : 'idle'
      const label = state === 'capturing' ? t('status.capturing') : state === 'failed' ? t('status.failed') : state === 'connected' ? t('status.connected') : t('status.idle')
      const dot = state === 'capturing' ? 'warn' : state === 'failed' ? 'err' : state === 'connected' ? 'ok' : ''
      return h('span', { className: 'ali-chip' }, [
        h('span', { key: 'dot', className: `ali-dot ${dot}` }),
        h('span', { key: 'label' }, label),
      ])
    }

    function Header({ listing, selectedSerial, onSelectDevice, onRefresh, capturing, error, snapshot, auto, onAuto, t }) {
      const devices = listing?.devices ?? []
      return h('header', { className: 'ali-header' }, [
        h('div', { key: 'brand', className: 'ali-brand' }, [
          h('span', { key: 'icon', className: 'ali-appicon' }, h(IconInspector, { size: 22 })),
          h('div', { key: 'copy', style: { minWidth: 0 } }, [
            h('h1', { key: 'title', className: 'ali-title' }, [
              t('app.title'),
              h('span', { key: 'badge', className: 'ali-titlebadge' }, t('app.badge')),
            ]),
            h('p', { key: 'sub', className: 'ali-subtitle' }, t('app.subtitle')),
          ]),
        ]),
        h('div', { key: 'tools', className: 'ali-toolbar' }, [
          h('label', { key: 'device', className: 'ali-selectwrap', title: t('device.label') }, [
            h('span', { key: 'sr', className: 'ali-sr' }, t('device.label')),
            h('select', {
              key: 'select',
              className: 'ali-select',
              value: selectedSerial,
              onChange: (event) => onSelectDevice(event.target.value),
              disabled: devices.length === 0,
              'aria-label': t('device.select'),
            }, devices.length === 0
              ? [h('option', { key: 'none', value: '' }, t('device.none'))]
              : devices.map((device) => h('option', { key: device.serial, value: device.serial }, `${device.label} · ${deviceStateLabel(device, t)}`))),
            h('span', { key: 'chev', className: 'ali-selectchevron' }, h(IconChevron, { size: 12 })),
          ]),
          h('button', {
            key: 'refresh',
            type: 'button',
            className: 'ali-button accent',
            onClick: onRefresh,
            disabled: capturing,
            title: t('actions.refresh'),
          }, [
            capturing ? h('span', { key: 'spin', className: 'ali-spinner small' }) : h(IconRefresh, { key: 'icon', size: 13 }),
            h('span', { key: 'label' }, t('actions.refresh')),
          ]),
          h('button', {
            key: 'auto',
            type: 'button',
            role: 'switch',
            'aria-checked': auto,
            className: `ali-switch${auto ? ' on' : ''}`,
            onClick: () => onAuto(!auto),
            title: t('actions.auto'),
          }, [
            h('span', { key: 'track', className: 'ali-switch-track' }, h('span', { className: 'ali-switch-thumb' })),
            h('span', { key: 'label' }, t('actions.auto')),
          ]),
          h(StatusPill, { key: 'status', capturing, error, hasSnapshot: Boolean(snapshot), t }),
        ]),
      ])
    }

    function ContextBar({ snapshot, listing, selectedSerial, t }) {
      const device = listing?.devices?.find((entry) => entry.serial === selectedSerial)
      const model = snapshot?.device?.model || device?.model || device?.label || selectedSerial
      const android = snapshot?.device
      const app = snapshot?.app
      const screen = snapshot?.screen
      const items = []
      if (model) items.push(h('span', { key: 'model', className: 'ali-chip' }, [h(IconPhone, { key: 'i', size: 12 }), h('strong', { key: 'm' }, model)]))
      if (android?.release || android?.sdk) {
        items.push(h('span', { key: 'android', className: 'ali-chip' }, t('meta.android', {
          release: android?.release ?? '?',
          sdk: android?.sdk ?? '?',
        })))
      }
      if (screen?.width > 0) {
        items.push(h('span', { key: 'resolution', className: 'ali-chip' }, t('meta.resolution', { width: screen.width, height: screen.height })))
      }
      if (screen?.densityDpi) {
        items.push(h('span', { key: 'density', className: 'ali-chip' }, t('meta.density', { density: screen.densityDpi })))
      }
      if (app?.packageName) {
        items.push(h('span', { key: 'app', className: 'ali-chip' }, [
          h('span', { key: 'k', style: { opacity: 0.7 } }, t('meta.activity')),
          h('span', { key: 'v', className: 'ali-chipmain', title: app.component ?? app.activity ?? app.packageName }, app.packageName),
        ]))
      }
      if (snapshot?.capturedAt) {
        items.push(h('span', { key: 'time', className: 'ali-chip' }, t('status.updated', { time: formatClock(snapshot.capturedAt) })))
        if (Number.isFinite(snapshot.durationMs)) {
          items.push(h('span', { key: 'duration', className: 'ali-chip' }, t('status.duration', { seconds: (snapshot.durationMs / 1000).toFixed(1) })))
        }
      }
      if (items.length === 0) return null
      return h('div', { className: 'ali-context' }, items)
    }

    function TreeRow({ row, expanded, selected, onToggle, onSelect, t }) {
      const node = row.node
      const hasChildren = Array.isArray(node.children) && node.children.length > 0
      const open = expanded.has(node.id)
      const Glyph = nodeGlyph(node)
      const inline = nodeInlineText(node)
      const hidden = node.visible === false || node.visibility === 'gone' || node.visibility === 'invisible'
      return h('div', {
        role: 'treeitem',
        'aria-level': row.depth + 1,
        'aria-selected': selected,
        'data-node-id': node.id,
        className: `ali-row${selected ? ' selected' : ''}${hidden ? ' hiddennode' : ''}`,
        style: { paddingLeft: `${3 + row.depth * 12}px` },
        tabIndex: 0,
        onClick: () => onSelect(node),
        onDoubleClick: hasChildren ? () => onToggle(node.id) : undefined,
        onKeyDown: (event) => {
          if (event.key === 'Enter' || event.key === ' ') {
            event.preventDefault()
            onSelect(node)
          } else if (event.key === 'ArrowRight' && hasChildren) {
            event.preventDefault()
            if (!open) onToggle(node.id)
          } else if (event.key === 'ArrowLeft' && hasChildren) {
            event.preventDefault()
            if (open) onToggle(node.id)
          }
        },
        title: [node.className, node.resourceId, inline].filter(Boolean).join('\n'),
      }, [
        hasChildren ? h('span', {
          key: 'chev',
          className: `ali-chevron clickable${open ? ' open' : ''}`,
          role: 'button',
          tabIndex: -1,
          'aria-label': open ? t('tree.collapse') : t('tree.expand'),
          onClick: (event) => {
            event.stopPropagation()
            onToggle(node.id)
          },
        }, h(IconChevron, { size: 11 })) : h('span', { key: 'chev', className: 'ali-chevron' }),
        h('span', { key: 'glyph', className: 'ali-nodeicon' }, h(Glyph, { size: 12 })),
        h('span', { key: 'label', className: 'ali-nodelabel' }, inline
          ? [
            h('span', { key: 'text', className: 'ali-textsnippet primary' }, inline),
            h('span', { key: 'class', className: 'ali-classtext secondary' }, node.shortClass || node.className),
          ]
          : [
            h('span', { key: 'class', className: 'ali-classtext' }, node.shortClass || node.className),
            node.idShort ? h('span', { key: 'id', className: 'ali-idtext' }, node.idShort) : null,
          ]),
        node.clickable ? h('span', { key: 'click', className: 'ali-clickdot', title: t('node.clickable') }) : null,
      ])
    }

    function TreePane({ snapshot, tab, setTab, tree, query, setQuery, expanded, onToggle, rows, capped, selectedId, onSelect, treeError, semanticsLoading, onReloadSemantics, t }) {
      const viewCount = snapshot?.viewTree?.count ?? 0
      const semanticCount = snapshot?.semantics?.count ?? 0
      const semanticCountLabel = snapshot?.semantics?.loaded ? formatCount(semanticCount) : '—'
      return h('section', { className: 'ali-panel' }, [
        h('div', { key: 'head', className: 'ali-panelhead' }, [
          h('span', { key: 'i', className: 'ali-panelheadicon' }, h(IconTree, { size: 13 })),
          h('span', { key: 't', className: 'ali-paneltitle' }, t('tree.title')),
          h('span', { key: 'm', className: 'ali-panelmeta' },
            tab === 'semantics' && semanticsLoading
              ? t('tree.semanticsLoading')
              : tree?.root
                ? t('tree.count', { count: formatCount(tree.count ?? 0) })
                : t('common.none')),
          tab === 'semantics' && snapshot?.semantics?.loaded
            ? h('button', {
              key: 'reload',
              type: 'button',
              className: 'ali-copybtn',
              title: t('tree.reloadSemantics'),
              'aria-label': t('tree.reloadSemantics'),
              onClick: onReloadSemantics,
              disabled: semanticsLoading,
            }, h(IconRefresh, { size: 12 }))
            : null,
        ]),
        h('div', { key: 'tabs', className: 'ali-tabs', role: 'tablist' }, [
          h('button', {
            key: 'views',
            type: 'button',
            role: 'tab',
            'aria-selected': tab === 'views',
            className: `ali-tab${tab === 'views' ? ' active' : ''}`,
            onClick: () => setTab('views'),
            title: t('tree.nativeHint'),
          }, [t('tabs.views'), h('span', { key: 'c', className: 'ali-tabcount' }, formatCount(viewCount))]),
          h('button', {
            key: 'semantics',
            type: 'button',
            role: 'tab',
            'aria-selected': tab === 'semantics',
            className: `ali-tab${tab === 'semantics' ? ' active' : ''}`,
            onClick: () => setTab('semantics'),
            title: t('tree.semanticHint'),
          }, [t('tabs.semantics'), h('span', { key: 'c', className: 'ali-tabcount' }, semanticCountLabel)]),
        ]),
        h('div', { key: 'search', className: 'ali-search' }, [
          h(IconSearch, { key: 'i', size: 13 }),
          h('input', {
            key: 'input',
            className: 'ali-searchinput',
            value: query,
            placeholder: t('tree.search'),
            'aria-label': t('tree.search'),
            onChange: (event) => setQuery(event.target.value),
          }),
          query.length > 0 ? h('button', {
            key: 'clear',
            type: 'button',
            className: 'ali-searchclear',
            title: t('tree.clearSearch'),
            'aria-label': t('tree.clearSearch'),
            onClick: () => setQuery(''),
          }, h(IconClose, { size: 10 })) : null,
        ]),
        h('div', { key: 'body', className: 'ali-tree', role: 'tree', 'aria-label': t('tree.title') },
          !tree?.root
            ? semanticsLoading && tab === 'semantics'
              ? h('div', { className: 'ali-empty' }, [
                h('span', { key: 'i', className: 'ali-spinner' }),
                h('span', { key: 't', className: 'ali-emptytitle' }, t('tree.semanticsLoading')),
                h('span', { key: 'd', className: 'ali-emptytext' }, t('tree.emptyHint')),
              ])
              : h('div', { className: 'ali-empty' }, [
                h('span', { key: 'i', className: 'ali-emptyicon' }, h(IconLayers, { size: 26 })),
                h('span', { key: 't', className: 'ali-emptytitle' }, treeError ? t('error.semantics.title') : tab === 'semantics' ? t('tree.semanticsEmpty') : t('tree.empty')),
                h('span', { key: 'd', className: 'ali-emptytext' }, treeError?.hint || treeError?.message || t('tree.emptyHint')),
                tab === 'semantics' ? h('button', {
                  key: 'load',
                  type: 'button',
                  className: 'ali-button accent',
                  onClick: onReloadSemantics,
                  style: { marginTop: '4px' },
                }, [h(IconRefresh, { key: 'i', size: 12 }), h('span', { key: 'l' }, t('tree.loadSemantics'))]) : null,
              ])
            : rows.length === 0
              ? h('div', { className: 'ali-empty' }, [
                h('span', { key: 'i', className: 'ali-emptyicon' }, h(IconSearch, { size: 24 })),
                h('span', { key: 't', className: 'ali-emptytitle' }, t('tree.noMatch')),
                h('span', { key: 'd', className: 'ali-emptytext' }, t('tree.noMatchHint')),
              ])
              : rows.map((row) => h(TreeRow, {
                key: row.node.id,
                row,
                expanded,
                selected: row.node.id === selectedId,
                onToggle,
                onSelect,
                t,
              })),
        ),
        capped ? h('div', { key: 'foot', className: 'ali-treefoot' }, t('tree.capped', { count: MAX_TREE_ROWS })) : null,
      ])
    }

    function DetailsPane({ selected, chainNodes, onSelect, onCopy, copied, snapshot, t }) {
      const ancestors = chainNodes.slice(0, -1)
      const omittedAncestors = Math.max(0, ancestors.length - 4)
      const visibleAncestors = omittedAncestors > 0 ? ancestors.slice(-4) : ancestors
      const displayAncestors = []
      for (const node of visibleAncestors) {
        const label = node.shortClass || node.className
        const previous = displayAncestors[displayAncestors.length - 1]
        if (previous !== undefined && previous.label === label) {
          previous.count += 1
          previous.node = node
        } else {
          displayAncestors.push({ label, node, count: 1 })
        }
      }
      return h('aside', { className: 'ali-panel ali-details' }, [
        h('div', { key: 'head', className: 'ali-panelhead' }, [
          h('span', { key: 'i', className: 'ali-panelheadicon' }, h(IconBox, { size: 13 })),
          h('span', { key: 't', className: 'ali-paneltitle' }, t('details.title')),
          selected ? h('span', { key: 'm', className: 'ali-panelmeta' }, selected.kind === 'view' ? t('type.view') : t('type.semantics')) : null,
        ]),
        selected
          ? h('div', { key: 'body', className: 'ali-detailbody' }, [
            h('div', { key: 'detailhead', className: 'ali-detailhead' }, [
              h('span', { key: 'glyph', className: 'ali-detailglyph' }, h(nodeGlyph(selected), { size: 15 })),
              h('div', { key: 'name', className: 'ali-detailclass' }, [
                selected.shortClass || selected.className,
                h('span', { key: 'type', className: 'ali-detailtype' }, selected.className),
              ]),
              h('button', {
                key: 'copy',
                type: 'button',
                className: `ali-copybtn${copied ? ' ok' : ''}`,
                onClick: () => onCopy(selected),
                title: copied ? t('actions.copied') : t('actions.copySelector'),
                'aria-label': t('actions.copySelector'),
              }, copied ? h(IconCheck, { size: 13 }) : h(IconCopy, { size: 13 })),
            ]),
            ancestors.length > 0 ? h(React.Fragment, { key: 'chainblock' }, [
              h('div', { key: 'label', className: 'ali-sectionlabel' }, t('details.parent')),
              h('div', {
                key: 'chain',
                className: 'ali-chain',
                title: ancestors.map((node) => node.shortClass || node.className).join(' / '),
              }, [
                omittedAncestors > 0
                  ? h('span', { key: 'ellipsis', className: 'ali-chainellipsis' }, `… ${omittedAncestors}`)
                  : null,
                ...displayAncestors.flatMap((entry, index) => [
                  index > 0 ? h('span', { key: `s${index}`, className: 'ali-chainsep' }, '/') : null,
                  h('button', {
                    key: `${entry.node.id}-${index}`,
                    type: 'button',
                    className: 'ali-chainnode',
                    onClick: () => onSelect(entry.node),
                    title: entry.node.className,
                  }, entry.count > 1 ? `${entry.label} ×${entry.count}` : entry.label),
                ]),
              ]),
            ]) : null,
            h('div', { key: 'attrs', className: 'ali-sectionlabel' }, t('details.attributes')),
            h('dl', { key: 'dl', className: 'ali-dl' }, [
              { label: t('fields.type'), value: selected.kind === 'view' ? t('type.view') : t('type.semantics') },
              { label: t('fields.class'), value: selected.className, code: true },
              selected.resourceId ? { label: t('fields.id'), value: selected.resourceId, code: true } : null,
              selected.text ? { label: t('fields.text'), value: selected.text } : null,
              selected.desc ? { label: t('fields.desc'), value: selected.desc } : null,
              selected.hint ? { label: t('fields.hint'), value: selected.hint } : null,
              selected.package ? { label: t('fields.package'), value: selected.package, code: true } : null,
              selected.bounds ? { label: t('fields.bounds'), value: `[${selected.bounds.left},${selected.bounds.top}][${selected.bounds.right},${selected.bounds.bottom}]`, code: true } : null,
              selected.bounds ? { label: t('fields.size'), value: `${selected.bounds.width} × ${selected.bounds.height} px` } : null,
              selected.visibility || typeof selected.visible === 'boolean'
                ? {
                  label: t('fields.visible'),
                  value: selected.visibility
                    ? t(`node.${selected.visibility}`)
                    : selected.visible ? t('common.yes') : t('common.no'),
                }
                : null,
              selected.drawingOrder !== undefined ? { label: t('fields.drawingOrder'), value: String(selected.drawingOrder) } : null,
              selected.activity ? { label: t('fields.activity'), value: selected.activity, code: true } : null,
              selected.flags ? { label: t('fields.flags'), value: selected.flags, code: true } : null,
              selected.hash ? { label: t('fields.hash'), value: selected.hash, code: true } : null,
            ].filter(Boolean).map((row, index) => h(React.Fragment, { key: `f${index}` }, [
              h('dt', { key: 't', className: 'ali-dt' }, row.label),
              h('dd', { key: 'd', className: 'ali-dd' }, row.code ? h('code', { className: 'ali-code' }, fieldValue(row.value, t)) : fieldValue(row.value, t)),
            ]))),
            h('div', { key: 'state', className: 'ali-sectionlabel' }, t('fields.state')),
            h('div', { key: 'flags', className: 'ali-flags' }, [
              ['visible', selected.visible],
              ['clickable', selected.clickable],
              ['longClickable', selected.longClickable],
              ['scrollable', selected.scrollable],
              ['enabled', selected.enabled],
              ['focused', selected.focused],
              ['selected', selected.selected],
              ['checked', selected.checked],
              ['password', selected.password],
            ].filter(([, value]) => value !== undefined).map(([key, value]) => h('span', {
              key,
              className: `ali-flag${value ? ' on' : ''}`,
            }, `${t(`fields.${key}`)} · ${value ? t('common.yes') : t('common.no')}`))),
            h('div', { key: 'selectorlabel', className: 'ali-sectionlabel' }, t('details.selector')),
            h('div', { key: 'selector', className: 'ali-selectorbox' }, [
              h('span', { key: 'text', className: 'ali-selectortext' }, selectorFor(selected)),
              h('button', {
                key: 'copy',
                type: 'button',
                className: `ali-copybtn${copied ? ' ok' : ''}`,
                onClick: () => onCopy(selected),
                title: copied ? t('actions.copied') : t('actions.copySelector'),
                'aria-label': t('actions.copySelector'),
              }, copied ? h(IconCheck, { size: 13 }) : h(IconCopy, { size: 13 })),
            ]),
          ])
          : h('div', { key: 'empty', className: 'ali-empty' }, [
            h('span', { key: 'i', className: 'ali-emptyicon' }, h(IconLayers, { size: 28 })),
            h('span', { key: 't', className: 'ali-emptytitle' }, t('details.empty')),
            h('span', { key: 'd', className: 'ali-emptytext' }, t('details.emptyHint')),
            snapshot?.app?.packageName ? h('span', { key: 'p', className: 'ali-path' }, snapshot.app.packageName) : null,
          ]),
      ])
    }

    function PreviewPane({ snapshot, tab, selected, chainNodes, root, mismatch, onPick, onRetry, onBounds, onInteraction, t }) {
      const areaRef = React.useRef(null)
      const size = useElementSize(areaRef)
      const [imageSrc, setImageSrc] = React.useState(null)
      const [imageLoading, setImageLoading] = React.useState(false)
      const [imageFailed, setImageFailed] = React.useState(false)
      const [imageError, setImageError] = React.useState('')
      const [live, setLive] = React.useState(false)
      const [liveState, setLiveState] = React.useState('idle')
      const [liveError, setLiveError] = React.useState('')
      const [hasLiveFrame, setHasLiveFrame] = React.useState(false)
      const [mode, setMode] = React.useState('inspect')
      const [hoveredNode, setHoveredNode] = React.useState(null)
      const [tapMark, setTapMark] = React.useState(null)
      const [controlError, setControlError] = React.useState('')
      const canvasRef = React.useRef(null)
      const liveFrameRef = React.useRef(false)
      const gestureRef = React.useRef(null)
      const imageRequestRef = React.useRef(0)
      const lastAutoRetryRef = React.useRef(0)
      const previousUrlRef = React.useRef(snapshot?.screenshotUrl ?? null)
      const screen = snapshot?.screen?.width > 0 && snapshot?.screen?.height > 0
        ? snapshot.screen
        : { width: 360, height: 800 }
      React.useEffect(() => {
        const url = snapshot?.screenshotUrl ?? null
        if (previousUrlRef.current === url) return
        previousUrlRef.current = url
        imageRequestRef.current += 1
        setImageSrc(null)
        setImageLoading(false)
        setImageFailed(false)
        setImageError('')
      }, [snapshot?.screenshotUrl])
      React.useEffect(() => () => {
        imageRequestRef.current += 1
      }, [])
      const padding = 28
      const availableWidth = Math.max(40, (size.width || Math.min(screen.width, 520)) - padding)
      const availableHeight = Math.max(40, (size.height || Math.min(screen.height, 680)) - padding)
      const scale = Math.min(availableWidth / screen.width, availableHeight / screen.height)
      const width = Math.max(1, Math.floor(screen.width * scale))
      const height = Math.max(1, Math.floor(screen.height * scale))
      const selectedStyle = mismatch ? null : outlineStyle(selected, screen)
      const parentStyles = mismatch
        ? []
        : chainNodes.slice(0, -1).map((node) => ({ node, style: outlineStyle(node, screen) })).filter((entry) => entry.style)
      const directSrc = snapshot?.screenshotUrl || null
      const displaySrc = imageSrc || directSrc
      const hasScreenshot = Boolean(displaySrc) && !imageFailed && !imageLoading
      const shotWarning = (snapshot?.warnings ?? []).find((warning) => warning?.code === 'SCREENSHOT_FAILED')

      const loadScreenshotFallback = async (url) => {
        if (!url) return
        const requestId = ++imageRequestRef.current
        setImageLoading(true)
        setImageError('')
        try {
          const response = await fetch(url, { cache: 'no-store', headers: { accept: 'image/png' } })
          if (!response.ok) {
            let payload = null
            try {
              payload = await response.json()
            } catch {
              payload = null
            }
            const failure = new Error(payload?.error?.message || `HTTP ${response.status}`)
            failure.status = response.status
            failure.code = payload?.error?.code
            throw failure
          }
          const blob = await response.blob()
          const dataUrl = await new Promise((resolve, reject) => {
            const reader = new FileReader()
            reader.onload = () => resolve(String(reader.result))
            reader.onerror = () => reject(new Error('screenshot data could not be read'))
            reader.readAsDataURL(blob)
          })
          if (requestId !== imageRequestRef.current) return
          setImageSrc(dataUrl)
          setImageFailed(false)
        } catch (failure) {
          if (requestId !== imageRequestRef.current) return
          const expired = failure?.status === 404 || failure?.status === 410 || failure?.code === 'SCREENSHOT_EXPIRED'
          const canAutoRetry = expired && Date.now() - lastAutoRetryRef.current > 15_000 && typeof onRetry === 'function'
          if (canAutoRetry) {
            lastAutoRetryRef.current = Date.now()
            setImageFailed(true)
            setImageError(failure?.message || 'screenshot expired')
            onRetry()
            return
          }
          setImageFailed(true)
          setImageError(failure?.message || 'screenshot request failed')
        } finally {
          if (requestId === imageRequestRef.current) setImageLoading(false)
        }
      }

      const onDirectImageError = () => {
        if (imageSrc) {
          setImageFailed(true)
          setImageError('screenshot data could not be displayed')
          return
        }
        if (!imageLoading) loadScreenshotFallback(directSrc)
      }

      const tRef = React.useRef(t)
      tRef.current = t
      React.useEffect(() => {
        if (!live) return undefined
        if (typeof VideoDecoder === 'undefined' || typeof EncodedVideoChunk === 'undefined') {
          setLiveError(tRef.current('live.unsupported'))
          setLive(false)
          return undefined
        }
        const controller = new AbortController()
        let cancelled = false
        let decoder = null
        let parser = null
        let canvasContext = null
        let gotFrame = false
        let retries = 0
        liveFrameRef.current = false
        setHasLiveFrame(false)
        setLiveError('')
        setLiveState('connecting')

        const firstFrameTimer = window.setTimeout(() => {
          if (cancelled || liveFrameRef.current) return
          setLiveError(tRef.current('live.timeout'))
          setLiveState('error')
          setLive(false)
          controller.abort()
        }, 12_000)

        const closeDecoder = () => {
          if (decoder === null) return
          try {
            decoder.close()
          } catch {
            /* A decoder can already be closed after a fatal error. */
          }
          decoder = null
        }

        const drawFrame = (frame) => {
          if (cancelled) {
            frame.close()
            return
          }
          const canvas = canvasRef.current
          if (!canvas) {
            frame.close()
            return
          }
          const width = frame.displayWidth || frame.codedWidth
          const height = frame.displayHeight || frame.codedHeight
          if (canvas.width !== width || canvas.height !== height) {
            canvas.width = width
            canvas.height = height
            canvasContext = null
          }
          canvasContext ??= canvas.getContext('2d')
          try {
            if (!canvasContext) {
              setLiveError('canvas 2d context is unavailable')
              setLiveState('error')
              setLive(false)
              return
            }
            canvasContext.drawImage(frame, 0, 0, width, height)
          } finally {
            frame.close()
          }
          if (!liveFrameRef.current) {
            window.clearTimeout(firstFrameTimer)
            liveFrameRef.current = true
            setHasLiveFrame(true)
            setLiveError('')
            setLiveState('playing')
          }
        }

        const configure = (config) => {
          closeDecoder()
          try {
            decoder = new VideoDecoder({
              output: drawFrame,
              error: (error) => {
                if (cancelled) return
                setLiveError(error?.message || 'video decoder failed')
                setLiveState('error')
                setLive(false)
              },
            })
            decoder.configure({
              codec: config.codec,
              description: config.description,
              optimizeForLatency: true,
            })
          } catch (error) {
            setLiveError(error?.message || 'video decoder could not be configured')
            setLiveState('error')
            setLive(false)
          }
        }

        const decode = (unit) => {
          if (cancelled || decoder === null) return
          if (decoder.decodeQueueSize > 8 && !unit.key) return
          try {
            decoder.decode(new EncodedVideoChunk({
              type: unit.key ? 'key' : 'delta',
              timestamp: unit.timestamp,
              data: unit.data,
            }))
          } catch (error) {
            setLiveError(error?.message || 'video frame decode failed')
            setLiveState('error')
            setLive(false)
          }
        }

        const delay = (ms) => new Promise((resolve) => window.setTimeout(resolve, ms))
        const connect = async () => {
          while (!cancelled) {
            setLiveState(retries === 0 ? 'connecting' : 'reconnecting')
            gotFrame = false
            try {
              const response = await fetch(`${API}/live?serial=${encodeURIComponent(snapshot.serial)}`, {
                signal: controller.signal,
                cache: 'no-store',
                headers: { accept: 'application/octet-stream' },
              })
              if (!response.ok) {
                let detail = ''
                try {
                  const payload = await response.json()
                  detail = payload?.error?.message || ''
                } catch {
                  detail = ''
                }
                throw new Error(detail || `live stream HTTP ${response.status}`)
              }
              if (!response.body) throw new Error('live stream has no body')
              const reader = response.body.getReader()
              parser = new H264AccessUnitParser(configure, (unit) => {
                gotFrame = true
                decode(unit)
              })
              setLiveState('streaming')
              try {
                while (!cancelled) {
                  const { done, value } = await reader.read()
                  if (done) break
                  if (value) parser.push(value)
                }
                if (!cancelled) parser.flush()
              } finally {
                try {
                  reader.releaseLock()
                } catch {
                  /* The stream may already be cancelled by the browser. */
                }
              }
              if (cancelled) return
              if (!gotFrame) throw new Error(tRef.current('live.failed'))
              retries = 0
              await delay(250)
            } catch (error) {
              if (cancelled || error?.name === 'AbortError') return
              retries += 1
              setLiveError(error?.message || tRef.current('live.failed'))
              setLiveState('error')
              if (retries >= 3) {
                setLive(false)
                return
              }
              await delay(1_500)
            }
          }
        }

        connect()
        return () => {
          cancelled = true
          window.clearTimeout(firstFrameTimer)
          controller.abort()
          closeDecoder()
          parser = null
        }
      }, [live, snapshot.serial])

      React.useEffect(() => {
        if (!tapMark) return undefined
        const timer = window.setTimeout(() => setTapMark(null), 600)
        return () => window.clearTimeout(timer)
      }, [tapMark])

      React.useEffect(() => {
        if (!live || mode !== 'inspect' || !snapshot?.serial || typeof onBounds !== 'function') return undefined
        let cancelled = false
        let timer
        const poll = async () => {
          try {
            const payload = await fetchJson(`${API}/bounds?serial=${encodeURIComponent(snapshot.serial)}`)
            if (!cancelled && payload?.ok) onBounds(payload)
          } catch {
            /* A transient bounds failure falls back to the last known tree. */
          } finally {
            if (!cancelled) timer = window.setTimeout(poll, 350)
          }
        }
        timer = window.setTimeout(poll, 250)
        return () => {
          cancelled = true
          window.clearTimeout(timer)
        }
      }, [live, mode, snapshot.serial, onBounds])

      const allOutlines = React.useMemo(() => {
        if (mode !== 'inspect') return []
        const nativeRoot = snapshot?.viewTree?.root
        const outlineRoot = nativeRoot && !geometryMismatch(nativeRoot, screen) ? nativeRoot : root
        return collectOutlines(outlineRoot, screen)
      }, [mode, root, screen, snapshot?.viewTree?.root])

      const eventPoint = (event) => {
        const rect = event.currentTarget.getBoundingClientRect()
        return {
          x: ((event.clientX - rect.left) / rect.width) * screen.width,
          y: ((event.clientY - rect.top) / rect.height) * screen.height,
        }
      }

      const sendInput = async (payload) => {
        setControlError('')
        try {
          const response = await fetch(`${API}/input?serial=${encodeURIComponent(snapshot.serial)}`, {
            method: 'POST',
            headers: { 'content-type': 'application/json', accept: 'application/json' },
            body: JSON.stringify(payload),
          })
          if (!response.ok) {
            let message = `HTTP ${response.status}`
            try {
              const body = await response.json()
              message = body?.error?.message || message
            } catch {
              /* Keep the HTTP status when the body is not JSON. */
            }
            throw new Error(message)
          }
          onInteraction?.()
        } catch (error) {
          setControlError(`${t('mode.controlError')}: ${error?.message || 'unknown error'}`)
        }
      }

      const onPointerDown = (event) => {
        if (mode !== 'control' || !snapshot || mismatch || event.button !== 0) return
        const point = eventPoint(event)
        gestureRef.current = {
          pointerId: event.pointerId,
          x: point.x,
          y: point.y,
          startedAt: Date.now(),
        }
        event.currentTarget.setPointerCapture?.(event.pointerId)
        event.preventDefault()
      }

      const onPointerMove = (event) => {
        if (mode !== 'inspect' || !root) return
        const point = eventPoint(event)
        const node = hitTest(root, point.x, point.y)
        setHoveredNode((previous) => previous?.id === node?.id ? previous : node ?? null)
      }

      const onPointerUp = (event) => {
        if (mode !== 'control') return
        const gesture = gestureRef.current
        if (!gesture || gesture.pointerId !== event.pointerId) return
        gestureRef.current = null
        event.currentTarget.releasePointerCapture?.(event.pointerId)
        const point = eventPoint(event)
        const distance = Math.hypot(point.x - gesture.x, point.y - gesture.y)
        if (distance < 12) {
          const x = Math.round(point.x)
          const y = Math.round(point.y)
          setTapMark({ x, y, key: Date.now() })
          sendInput({ action: 'tap', x, y })
        } else {
          const duration = Math.max(50, Math.min(1_000, Date.now() - gesture.startedAt))
          sendInput({
            action: 'swipe',
            x: Math.round(gesture.x),
            y: Math.round(gesture.y),
            x2: Math.round(point.x),
            y2: Math.round(point.y),
            duration,
          })
        }
      }

      const onPointerCancel = () => {
        gestureRef.current = null
      }

      const onDeviceClick = (event) => {
        if (mode !== 'inspect' || !snapshot || mismatch || screen.width <= 0) return
        const point = eventPoint(event)
        const node = hitTest(root, point.x, point.y)
        onPick(node)
      }

      const hoveredStyle = mode === 'inspect' && hoveredNode && hoveredNode.id !== selected?.id
        ? outlineStyle(hoveredNode, screen)
        : null
      return h('section', { className: 'ali-panel' }, [
        h('div', { key: 'head', className: 'ali-panelhead' }, [
          h('span', { key: 'i', className: 'ali-panelheadicon' }, h(IconPhone, { size: 13 })),
          h('span', { key: 't', className: 'ali-paneltitle' }, t('preview.title')),
          h('span', { key: 'm', className: 'ali-panelmeta' },
            live
              ? liveState === 'playing'
                ? t('live.live')
                : liveState === 'error'
                  ? t('live.failed')
                  : liveState === 'reconnecting'
                    ? t('live.reconnecting')
                    : t('live.connecting')
              : t('preview.fit')),
          h('div', { key: 'modes', className: 'ali-modes', role: 'group', 'aria-label': t('mode.inspect') }, [
            h('button', {
              key: 'inspect',
              type: 'button',
              className: `ali-modebtn${mode === 'inspect' ? ' active' : ''}`,
              title: t('mode.inspectHint'),
              onClick: () => {
                setMode('inspect')
                setControlError('')
                onInteraction?.()
              },
            }, t('mode.inspect')),
            h('button', {
              key: 'control',
              type: 'button',
              className: `ali-modebtn${mode === 'control' ? ' active' : ''}`,
              title: t('mode.controlHint'),
              onClick: () => {
                setMode('control')
                setHoveredNode(null)
                setControlError('')
                if (!live) setLive(true)
              },
            }, t('mode.control')),
          ]),
          h('button', {
            key: 'live',
            type: 'button',
            className: `ali-livebtn${live ? ' active' : ''}`,
            title: live ? t('live.stop') : t('live.start'),
            onClick: () => {
              setLive((value) => {
                if (value) return false
                setLiveError('')
                return true
              })
            },
          }, [
            live ? h('span', { key: 'dot', className: 'ali-livedot' }) : h(IconVideo, { key: 'i', size: 11 }),
            h('span', { key: 'l' }, live ? t('live.stop') : t('live.start')),
          ]),
        ]),
        h('div', { key: 'body', className: 'ali-previewbody', ref: areaRef }, [
          h('div', {
            key: 'device',
            className: 'ali-device',
            style: { width: `${width}px`, height: `${height}px`, cursor: mismatch ? 'default' : mode === 'control' ? 'pointer' : 'crosshair', touchAction: mode === 'control' ? 'none' : 'auto' },
            onClick: onDeviceClick,
            onPointerDown,
            onPointerMove,
            onPointerUp,
            onPointerCancel,
            onPointerLeave: () => setHoveredNode(null),
            role: 'img',
            'aria-label': t('preview.title'),
          }, [
            live ? h('canvas', {
              key: 'canvas',
              ref: canvasRef,
              className: 'ali-livecanvas',
              style: { display: hasLiveFrame ? 'block' : 'none' },
            }) : null,
            !live || !hasLiveFrame
              ? hasScreenshot
                ? h('img', {
                  key: 'img',
                  src: displaySrc,
                  alt: t('preview.title'),
                  draggable: false,
                  onError: onDirectImageError,
                })
                : imageLoading
                  ? h('div', { key: 'loading', className: 'ali-noshot' }, [
                    h('span', { key: 'i', className: 'ali-spinner' }),
                    h('span', { key: 't', className: 'ali-noshottitle' }, t('preview.loading')),
                  ])
                  : live
                    ? h('div', { key: 'livewait', className: 'ali-noshot' }, [
                      liveError ? h(IconWarning, { key: 'i', size: 26 }) : h('span', { key: 'i', className: 'ali-spinner' }),
                      h('span', { key: 't', className: 'ali-noshottitle' }, liveError ? t('live.failed') : t('live.connecting')),
                      liveError ? h('span', { key: 'd', className: 'ali-noshottext' }, liveError) : null,
                    ])
                    : h('div', { key: 'no', className: 'ali-noshot' }, [
                      h(IconPhone, { key: 'i', size: 28 }),
                      h('span', { key: 't', className: 'ali-noshottitle' }, imageFailed ? t('preview.imageLoadFailed') : t('preview.noScreenshot')),
                      h('span', { key: 'd', className: 'ali-noshottext' },
                        imageFailed
                          ? imageError || t('preview.imageLoadFailedHint')
                          : shotWarning?.message || t('preview.secure')),
                      shotWarning?.hint && !imageFailed ? h('span', { key: 'h', className: 'ali-noshottext' }, shotWarning.hint) : null,
                      h('button', {
                        key: 'retry',
                        type: 'button',
                        className: 'ali-button accent',
                        style: { marginTop: '5px' },
                        onClick: (event) => {
                          event.stopPropagation()
                          onRetry?.()
                        },
                      }, [h(IconRefresh, { key: 'r', size: 12 }), h('span', { key: 'l' }, t('preview.retry'))]),
                    ])
              : null,
            mode === 'inspect' ? allOutlines.map((entry) => h('span', {
              key: `all-${entry.id}`,
              className: 'ali-outline all',
              style: entry.style,
            })) : null,
            hoveredStyle ? h('span', { key: 'hover', className: 'ali-outline hover', style: hoveredStyle }) : null,
            mode === 'inspect' ? parentStyles.map((entry) => h('span', {
              key: `p-${entry.node.id}`,
              className: 'ali-outline parent',
              style: entry.style,
            })) : null,
            mode === 'inspect' && selectedStyle ? h('span', { key: 'selected', className: 'ali-outline', style: selectedStyle }) : null,
            tapMark ? h('span', {
              key: `tap-${tapMark.key}`,
              className: 'ali-tapmark',
              style: {
                left: `${(tapMark.x / screen.width) * 100}%`,
                top: `${(tapMark.y / screen.height) * 100}%`,
              },
            }) : null,
          ]),
        ]),
        h('div', { key: 'foot', className: 'ali-previewfoot' }, [
          h('span', { key: 'info', className: 'ali-previewinfo', style: mismatch && mode === 'inspect' ? { color: 'var(--dsw-alias-state-warn-primary)' } : undefined },
            mode === 'control'
              ? t('mode.controlHint')
              : mismatch
                ? t('preview.geometryMismatch')
                : selected
                  ? [h('strong', { key: 'n' }, selected.shortClass || selected.className), selected.bounds ? ` · ${selected.bounds.width}×${selected.bounds.height}` : '']
                  : live && tab === 'semantics'
                    ? t('mode.semanticsOverlayHint')
                    : live ? t('live.hint') : t('preview.hint')),
          mode === 'control'
            ? h('span', { key: 'controls', className: 'ali-controlbuttons' }, [
              h('button', {
                key: 'back',
                type: 'button',
                className: 'ali-controlbtn',
                onClick: () => sendInput({ action: 'key', key: 'KEYCODE_BACK' }),
              }, t('mode.back')),
              h('button', {
                key: 'home',
                type: 'button',
                className: 'ali-controlbtn',
                onClick: () => sendInput({ action: 'key', key: 'KEYCODE_HOME' }),
              }, t('mode.home')),
            ])
            : mismatch ? null : h('span', { key: 'legend', className: 'ali-legend' }, [
              h('span', { key: 's', className: 'ali-legenditem' }, [h('span', { className: 'ali-swatch' }), t('preview.selectedLegend')]),
              chainNodes.length > 1 ? h('span', { key: 'p', className: 'ali-legenditem' }, [h('span', { className: 'ali-swatch dashed' }), t('preview.parentLegend')]) : null,
            ]),
        ]),
        (controlError || liveError) ? h('div', { key: 'liveerror', className: 'ali-liveerror' }, [
          h(IconWarning, { key: 'i', size: 12 }),
          h('span', { key: 'm' }, controlError || liveError),
        ]) : null,
      ])
    }

    function WarningBar({ warnings, t }) {
      if (!Array.isArray(warnings) || warnings.length === 0) return null
      const first = warnings[0]
      return h('div', { className: 'ali-warning' }, [
        h('span', { key: 'i', style: { color: 'var(--dsw-alias-state-warn-primary)', flex: 'none', display: 'inline-flex' } }, h(IconWarning, { size: 14 })),
        h('div', { key: 'body', className: 'ali-warningmsg' }, [
          h('strong', { key: 't' }, `${t('warning.title')} `),
          first.message || first.code,
          warnings.length > 1 ? ` · +${warnings.length - 1}` : null,
        ]),
      ])
    }

    function Welcome({ listing, loading, error, onRetry, t }) {
      if (loading) {
        return h('div', { className: 'ali-welcome' }, h('div', { className: 'ali-welcomecard' }, [
          h('div', { key: 'art', className: 'ali-welcomeart' }, h(PhoneArt)),
          h('div', { key: 'body', className: 'ali-welcomebody' }, [
            h('div', { className: 'ali-skeleton' }, [
              h('span', { className: 'ali-spinner' }),
              h('span', null, t('welcome.loading')),
            ]),
          ]),
        ]))
      }
      const devices = listing?.devices ?? []
      const adb = listing?.adb
      if (error && devices.length === 0) return h(ErrorPane, { error, onRetry, t })
      return h('div', { className: 'ali-welcome' }, h('div', { className: 'ali-welcomecard' }, [
        h('div', { key: 'art', className: 'ali-welcomeart' }, h(PhoneArt)),
        h('div', { key: 'body', className: 'ali-welcomebody' }, [
          h('h2', { key: 't', className: 'ali-welcometitle' }, t('welcome.title')),
          h('p', { key: 'd', className: 'ali-welcomedesc' }, t('welcome.desc')),
          h('div', { key: 'steps', className: 'ali-steps' }, [
            ['1', 'welcome.step1', 'welcome.step1hint'],
            ['2', 'welcome.step2', 'welcome.step2hint'],
            ['3', 'welcome.step3', 'welcome.step3hint'],
          ].map(([num, title, hint]) => h('div', { key: num, className: 'ali-step' }, [
            h('span', { key: 'n', className: 'ali-stepnum' }, num),
            h('div', { key: 'c' }, [
              h('div', { key: 't', className: 'ali-steptitle' }, t(title)),
              h('div', { key: 'h', className: 'ali-stephint' }, t(hint)),
            ]),
          ]))),
          h('div', { key: 'foot', className: 'ali-welcomefoot' }, [
            h('div', { key: 'path', className: 'ali-pathrow' }, [
              h('span', { key: 'label' }, adb?.available ? t('welcome.adbFound') : t('welcome.adbMissing')),
              h('code', { key: 'path', className: `ali-path ${adb?.available ? 'ok' : 'err'}` }, adb?.path || 'adb'),
            ]),
            adb?.available === false ? h('div', { key: 'hint', className: 'ali-stephint' }, t('welcome.config')) : null,
            devices.length > 0 ? h('div', { key: 'devices', className: 'ali-devices' },
              devices.map((device) => h('div', { key: device.serial, className: 'ali-deviceitem' }, [
                h('span', { key: 'dot', className: `ali-dot ${device.online ? 'ok' : device.state === 'unauthorized' ? 'warn' : 'err'}` }),
                h('strong', { key: 'm' }, device.label),
                h('span', { key: 's' }, ` · ${deviceStateLabel(device, t)}`),
              ]))) : h('div', { key: 'none', className: 'ali-stephint' }, t('welcome.noDevice')),
            h('div', { key: 'actions', className: 'ali-erroractions' }, [
              h('button', { key: 'retry', type: 'button', className: 'ali-button accent', onClick: onRetry }, [
                h(IconRefresh, { key: 'i', size: 13 }),
                h('span', { key: 'l' }, t('actions.detect')),
              ]),
            ]),
          ]),
        ]),
      ]))
    }

    function ErrorPane({ error, onRetry, t }) {
      const copy = errorCopy(error, t)
      return h('div', { className: 'ali-welcome' }, h('div', { className: 'ali-errorcard' }, [
        h('div', { key: 'head', className: 'ali-errorhead' }, [
          h(IconWarning, { key: 'i', size: 18 }),
          h('span', { key: 't' }, copy.title),
        ]),
        h('p', { key: 'message', className: 'ali-errormessage' }, copy.message),
        error?.hint ? h('p', { key: 'hint', className: 'ali-errormessage', style: { marginTop: 4 } }, error.hint) : null,
        h('span', { key: 'code', className: 'ali-errorcode' }, error?.code || 'ERROR'),
        h('div', { key: 'actions', className: 'ali-erroractions' }, [
          h('button', { key: 'retry', type: 'button', className: 'ali-button accent', onClick: onRetry }, [
            h(IconRefresh, { key: 'i', size: 13 }),
            h('span', { key: 'l' }, t('actions.retry')),
          ]),
        ]),
        h('details', { key: 'details', className: 'ali-techdetails' }, [
          h('summary', { key: 's' }, t('error.details')),
          h('pre', { key: 'p' }, JSON.stringify({ code: error?.code, message: error?.message, hint: error?.hint, details: error?.details }, null, 2)),
        ]),
      ]))
    }

    function LayoutInspectorPage({ t }) {
      const [listing, setListing] = React.useState(null)
      const [snapshot, setSnapshot] = React.useState(null)
      const [selectedSerial, setSelectedSerial] = React.useState('')
      const [loadingDevices, setLoadingDevices] = React.useState(true)
      const [capturing, setCapturing] = React.useState(false)
      const [error, setError] = React.useState(null)
      const [auto, setAuto] = React.useState(() => readStored(AUTO_KEY) === 'true')
      const [tab, setTab] = React.useState('views')
      const [query, setQuery] = React.useState('')
      const [expanded, setExpanded] = React.useState(() => new Set())
      const [selectedId, setSelectedId] = React.useState(null)
      const [copied, setCopied] = React.useState(false)
      const [semanticsLoading, setSemanticsLoading] = React.useState(false)

      const selectedSerialRef = React.useRef('')
      const requestIdRef = React.useRef(0)
      const abortRef = React.useRef(null)
      const capturingRef = React.useRef(false)
      const semanticsAbortRef = React.useRef(null)
      const semanticsRequestRef = React.useRef(0)
      const semanticsInFlightRef = React.useRef(false)
      const previousRootKeyRef = React.useRef('')
      const didInitTabRef = React.useRef(false)
      const treeRef = React.useRef(null)
      const semanticsSignatureRef = React.useRef('')
      const lastComponentRef = React.useRef('')
      const semanticsTimerRef = React.useRef(null)
      const semanticsStaleRef = React.useRef(false)
      const lastViewSignatureRef = React.useRef('')
      const scheduleSemanticsRef = React.useRef(null)

      React.useEffect(() => {
        selectedSerialRef.current = selectedSerial
        if (selectedSerial) writeStored(SERIAL_KEY, selectedSerial)
      }, [selectedSerial])

      React.useEffect(() => {
        writeStored(AUTO_KEY, auto ? 'true' : 'false')
      }, [auto])

      React.useEffect(() => () => {
        abortRef.current?.abort()
        semanticsAbortRef.current?.abort()
      }, [])

      const capture = React.useCallback(async (serial, quiet = false) => {
        if (!serial) return
        capturingRef.current = true
        abortRef.current?.abort()
        const controller = new AbortController()
        abortRef.current = controller
        const requestId = ++requestIdRef.current
        if (!quiet) setError(null)
        setCapturing(true)
        try {
          const payload = await fetchJson(`${API}/snapshot?serial=${encodeURIComponent(serial)}`, { signal: controller.signal })
          if (requestId !== requestIdRef.current) return
          setSnapshot((previous) => {
            const preserveSemantics = previous && previous.serial === payload.serial && previous.semantics?.loaded === true
            const semanticsWarnings = preserveSemantics
              ? (previous.warnings ?? []).filter((warning) => warning?.code === 'EMPTY_SEMANTICS' || warning?.code === 'UIAUTOMATOR_FAILED' || warning?.code === 'UIAUTOMATOR_BUSY')
              : []
            return {
              ...payload,
              semantics: preserveSemantics ? previous.semantics : payload.semantics,
              warnings: mergeWarnings(payload.warnings, semanticsWarnings),
            }
          })
          const viewSignature = treeSignature(payload.viewTree?.root)
          if (viewSignature && viewSignature !== lastViewSignatureRef.current) {
            lastViewSignatureRef.current = viewSignature
            semanticsStaleRef.current = true
            scheduleSemanticsRef.current?.(1_500)
          }
          setError(null)
          setSelectedSerial(payload.serial || serial)
        } catch (failure) {
          if (failure?.name === 'AbortError') return
          if (requestId !== requestIdRef.current) return
          setError(failure)
        } finally {
          if (requestId === requestIdRef.current) {
            capturingRef.current = false
            setCapturing(false)
          }
        }
      }, [])

      const applyBounds = React.useCallback((payload) => {
        const nextViewSignature = treeSignature(payload.viewTree?.root)
        if (nextViewSignature && nextViewSignature !== lastViewSignatureRef.current) {
          lastViewSignatureRef.current = nextViewSignature
          semanticsStaleRef.current = true
          scheduleSemanticsRef.current?.(1_500)
        }
        setSnapshot((previous) => {
          if (!previous || previous.serial !== payload.serial) return previous
          const candidate = payload.viewTree
          const compatible = candidate?.root
            && (!previous.viewTree?.root || !geometryMismatch(candidate.root, previous.screen))
          return {
            ...previous,
            viewTree: compatible ? candidate : previous.viewTree,
            app: payload.app ?? previous.app,
          }
        })
      }, [])

      const loadSemantics = React.useCallback(async (serial, options = {}) => {
        if (!serial) return
        const quiet = options.quiet === true
        semanticsAbortRef.current?.abort()
        const controller = new AbortController()
        semanticsAbortRef.current = controller
        const requestId = ++semanticsRequestRef.current
        semanticsInFlightRef.current = true
        if (quiet) setSemanticsLoading(false)
        else setSemanticsLoading(true)
        try {
          const payload = await fetchJson(`${API}/semantics?serial=${encodeURIComponent(serial)}`, { signal: controller.signal })
          if (requestId !== semanticsRequestRef.current) return
          const nextSignature = treeSignature(payload.semantics?.root)
          const sameTree = semanticsSignatureRef.current.length > 0
            && nextSignature.length > 0
            && semanticsSignatureRef.current === nextSignature
          if (sameTree) {
            semanticsStaleRef.current = false
            return
          }
          if (semanticsSignatureRef.current && nextSignature && semanticsSignatureRef.current !== nextSignature) {
            setSelectedId(null)
            setExpanded(defaultExpanded(payload.semantics.root))
          }
          semanticsSignatureRef.current = nextSignature
          semanticsStaleRef.current = false
          setSnapshot((previous) => {
            if (!previous || previous.serial !== serial) return previous
            return {
              ...previous,
              semantics: payload.semantics,
              warnings: mergeWarnings(previous.warnings, payload.warnings),
            }
          })
        } catch (failure) {
          if (failure?.name === 'AbortError') return
          if (requestId !== semanticsRequestRef.current) return
          semanticsStaleRef.current = false
          setSnapshot((previous) => {
            if (!previous || previous.serial !== serial) return previous
            return {
              ...previous,
              semantics: {
                ...previous.semantics,
                loaded: true,
                root: null,
                count: 0,
                error: {
                  code: failure?.code ?? 'UIAUTOMATOR_FAILED',
                  message: failure?.message ?? 'uiautomator dump 失败',
                  hint: failure?.hint,
                },
              },
            }
          })
        } finally {
          if (requestId === semanticsRequestRef.current) {
            semanticsInFlightRef.current = false
            if (!quiet) setSemanticsLoading(false)
          }
        }
      }, [])

      const scheduleSemanticsRefresh = React.useCallback((delay = 1_500) => {
        if (tab !== 'semantics' || !selectedSerial) return
        if (semanticsTimerRef.current !== null) window.clearTimeout(semanticsTimerRef.current)
        semanticsTimerRef.current = window.setTimeout(() => {
          semanticsTimerRef.current = null
          if (semanticsInFlightRef.current) {
            scheduleSemanticsRefresh(800)
            return
          }
          loadSemantics(selectedSerial, { quiet: true })
        }, delay)
      }, [tab, selectedSerial, loadSemantics])
      scheduleSemanticsRef.current = scheduleSemanticsRefresh

      React.useEffect(() => () => {
        if (semanticsTimerRef.current !== null) {
          window.clearTimeout(semanticsTimerRef.current)
          semanticsTimerRef.current = null
        }
      }, [tab, selectedSerial])

      const loadDevices = React.useCallback(async () => {
        setLoadingDevices(true)
        try {
          const payload = await fetchJson(`${API}/devices`)
          setListing(payload)
          setError(null)
          const devices = Array.isArray(payload.devices) ? payload.devices : []
          const previous = selectedSerialRef.current
          const stored = readStored(SERIAL_KEY)
          const preferred =
            devices.find((device) => device.online && device.serial === previous) ||
            devices.find((device) => device.online && device.serial === stored) ||
            devices.find((device) => device.online && device.serial === payload.selected) ||
            devices.find((device) => device.online)
          if (preferred) {
            setSelectedSerial(preferred.serial)
            if (!previous && !stored) writeStored(SERIAL_KEY, preferred.serial)
            return preferred.serial
          }
          setSelectedSerial('')
          setSnapshot(null)
          return ''
        } catch (failure) {
          setError(failure)
          return ''
        } finally {
          setLoadingDevices(false)
        }
      }, [])

      React.useEffect(() => {
        loadDevices()
        return () => abortRef.current?.abort()
      }, [loadDevices])

      React.useEffect(() => {
        if (!selectedSerial) return
        capture(selectedSerial)
      }, [selectedSerial, capture])

      React.useEffect(() => {
        if (!auto) return undefined
        const timer = window.setInterval(() => {
          if (document.visibilityState !== 'visible') return
          const serial = selectedSerialRef.current
          if (serial && !capturingRef.current && !semanticsLoading) capture(serial, true)
        }, 6000)
        return () => window.clearInterval(timer)
      }, [auto, capture, semanticsLoading])

      React.useEffect(() => {
        if (!copied) return undefined
        const timer = window.setTimeout(() => setCopied(false), 1600)
        return () => window.clearTimeout(timer)
      }, [copied])

      const tree = tab === 'views' ? snapshot?.viewTree : snapshot?.semantics
      const root = tree?.root ?? null
      const index = React.useMemo(() => buildIndex(root), [root])
      const rowsResult = React.useMemo(() => buildRows(root, expanded, query), [root, expanded, query])
      const selected = selectedId ? index.byId.get(selectedId) ?? null : null
      const chain = selected ? chainOf(selected.id, index.parent) : []
      const chainNodes = chain.map((id) => index.byId.get(id)).filter(Boolean)
      const mismatch = geometryMismatch(root, snapshot?.screen)

      React.useEffect(() => {
        if (!root) return
        const key = `${tab}:${root.id}`
        if (previousRootKeyRef.current === key) return
        previousRootKeyRef.current = key
        setExpanded(defaultExpanded(root))
        setSelectedId(null)
      }, [root, tab])

      React.useEffect(() => {
        if (selectedId && root && !index.byId.has(selectedId)) setSelectedId(null)
      }, [index, root, selectedId])

      React.useEffect(() => {
        if (!snapshot || didInitTabRef.current) return
        didInitTabRef.current = true
        const hasViews = Boolean(snapshot.viewTree?.root)
        const mismatched = geometryMismatch(snapshot.viewTree?.root, snapshot.screen)
        if (!hasViews || snapshot.viewTree.count < 12 || mismatched) setTab('semantics')
        else setTab('views')
      }, [snapshot])

      React.useEffect(() => {
        if (tab !== 'semantics' || !selectedSerial || !snapshot) return
        if (snapshot.semantics?.loaded === true && !semanticsStaleRef.current) return
        scheduleSemanticsRefresh(snapshot.semantics?.loaded ? 1_200 : 800)
      }, [tab, selectedSerial, snapshot?.semantics?.loaded, scheduleSemanticsRefresh])

      const onInteraction = React.useCallback(() => {
        semanticsAbortRef.current?.abort()
        semanticsRequestRef.current += 1
        semanticsInFlightRef.current = false
        semanticsStaleRef.current = true
        scheduleSemanticsRef.current?.(1_500)
      }, [])

      React.useEffect(() => {
        const key = snapshot?.app?.component || snapshot?.app?.packageName || ''
        if (key.length === 0) return
        if (lastComponentRef.current.length > 0 && lastComponentRef.current !== key) {
          lastComponentRef.current = key
          semanticsSignatureRef.current = ''
          semanticsAbortRef.current?.abort()
          semanticsRequestRef.current += 1
          semanticsInFlightRef.current = false
          semanticsStaleRef.current = true
          setSelectedId(null)
          setExpanded(new Set())
          scheduleSemanticsRef.current?.(1_200)
          if (snapshot.semantics?.loaded === true || snapshot.semantics?.root) {
            setSnapshot((previous) => previous === null ? previous : {
              ...previous,
              semantics: { root: null, count: 0, truncated: false, loaded: false },
            })
          }
          return
        }
        lastComponentRef.current = key
      }, [snapshot?.app?.component, snapshot?.app?.packageName, snapshot])

      React.useEffect(() => {
        if (!selectedId) return
        const container = treeRef.current
        if (!container) return
        const node = container.querySelector(`[data-node-id="${selectedId}"]`)
        if (node && typeof node.scrollIntoView === 'function') {
          node.scrollIntoView({ block: 'nearest' })
        }
      }, [selectedId, rowsResult])

      const toggleExpanded = React.useCallback((id) => {
        setExpanded((previous) => {
          const next = new Set(previous)
          if (next.has(id)) next.delete(id)
          else next.add(id)
          return next
        })
      }, [])

      const selectNode = React.useCallback((node, reveal = false) => {
        if (!node) {
          setSelectedId(null)
          return
        }
        setSelectedId(node.id)
        if (reveal) {
          setExpanded((previous) => {
            const next = new Set(previous)
            for (const id of chainOf(node.id, index.parent)) next.add(id)
            return next
          })
        }
      }, [index.parent])

      const copyText = async (text) => {
        try {
          if (navigator.clipboard?.writeText) {
            await navigator.clipboard.writeText(text)
          } else {
            const area = document.createElement('textarea')
            area.value = text
            area.setAttribute('readonly', '')
            area.style.position = 'fixed'
            area.style.opacity = '0'
            document.body.appendChild(area)
            area.select()
            document.execCommand('copy')
            area.remove()
          }
          setCopied(true)
        } catch {
          setCopied(false)
        }
      }

      const refresh = async () => {
        setError(null)
        const previous = selectedSerialRef.current
        const serial = await loadDevices()
        if (serial && (serial === previous || serial === selectedSerialRef.current)) {
          await capture(serial)
        }
      }

      const retryEverything = async () => {
        setError(null)
        const previous = selectedSerialRef.current
        const serial = await loadDevices()
        if (serial && serial === previous) await capture(serial)
      }

      const treeError = tab === 'semantics' ? snapshot?.semantics?.error : null
      const warningProps = snapshot?.warnings ?? []
      const showWelcome = !snapshot && !capturing && !error
      const showError = !snapshot && !capturing && error

      return h('div', { className: 'ali-page' }, [
        h('style', { key: 'style' }, CSS),
        h(Header, {
          key: 'header',
          listing,
          selectedSerial,
          onSelectDevice: (serial) => {
            if (serial === selectedSerial) return
            abortRef.current?.abort()
            semanticsAbortRef.current?.abort()
            setSemanticsLoading(false)
            setSelectedSerial(serial)
            setSnapshot(null)
            setSelectedId(null)
            setError(null)
            didInitTabRef.current = false
          },
          onRefresh: refresh,
          capturing,
          error,
          snapshot,
          auto,
          onAuto: setAuto,
          t,
        }),
        h(ContextBar, { key: 'context', snapshot, listing, selectedSerial, t }),
        warningProps.length > 0 ? h(WarningBar, { key: 'warning', warnings: warningProps, t }) : null,
        error && snapshot ? h(WarningBar, {
          key: 'errorwarning',
          warnings: [{ message: errorCopy(error, t).message }],
          t,
        }) : null,
        showWelcome ? h(Welcome, { key: 'welcome', listing, loading: loadingDevices, error, onRetry: retryEverything, t }) : null,
        showError ? h(ErrorPane, { key: 'error', error, onRetry: retryEverything, t }) : null,
        capturing && !snapshot ? h('div', { key: 'loading', className: 'ali-welcome' }, h('div', { className: 'ali-welcomecard' }, [
          h('div', { key: 'art', className: 'ali-welcomeart' }, h(PhoneArt)),
          h('div', { key: 'body', className: 'ali-welcomebody' }, h('div', { className: 'ali-skeleton' }, [
            h('span', { className: 'ali-spinner' }),
            h('span', null, t('welcome.checking')),
          ])),
        ])) : null,
        snapshot && !showWelcome && !showError ? h('div', { key: 'main', className: 'ali-main' }, [
          h('div', { key: 'treepane', ref: treeRef, style: { display: 'contents' } }, h(TreePane, {
            snapshot,
            tab,
            setTab: (nextTab) => {
              setTab(nextTab)
              setSelectedId(null)
            },
            tree,
            query,
            setQuery,
            expanded,
            onToggle: toggleExpanded,
            rows: rowsResult.rows,
            capped: rowsResult.capped,
            selectedId,
            onSelect: (node) => selectNode(node),
            treeError,
            semanticsLoading,
            onReloadSemantics: () => loadSemantics(selectedSerial),
            t,
          })),
          h(PreviewPane, {
            key: 'preview',
            snapshot,
            tab,
            selected,
            chainNodes,
            root,
            mismatch,
            onPick: (node) => selectNode(node, true),
            onRetry: refresh,
            onBounds: applyBounds,
            onInteraction,
            t,
          }),
          h(DetailsPane, {
            key: 'details',
            selected,
            chainNodes,
            onSelect: (node) => selectNode(node, true),
            onCopy: (node) => copyText(selectorFor(node)),
            copied,
            snapshot,
            t,
          }),
        ]) : null,
      ])
    }

    function PanelIcon({ size = 18, active = false }) {
      return h('span', {
        style: {
          display: 'inline-flex',
          alignItems: 'center',
          justifyContent: 'center',
          color: active ? 'var(--dsw-alias-brand-primary)' : 'currentColor',
        },
      }, h(IconInspector, { size }))
    }

    return {
      inject: ['slots', 'locale'],
      apply(ctx) {
        ctx.effect(
          () => ctx.locale.register(NS, { zh, en }),
          'android-layout-inspector: dictionaries',
        )
        const t = ctx.locale.bind(NS)
        ctx.slots.inject('sidebar.panellist', () => ctx.slots.register({
          name: 'sidebar.panellist',
          id: PANEL_ID,
          order: 20,
          label: () => t('panel.title'),
        }, PanelIcon))
        ctx.slots.inject('main', () => ctx.slots.register({
          name: 'main',
          key: PANEL_ID,
          locale: NS,
        }, LayoutInspectorPage))
      },
    }
  },
})
