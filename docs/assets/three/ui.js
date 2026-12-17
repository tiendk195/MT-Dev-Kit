// Paints the MT Dev Kit (ANVIL) app interface into a 2D canvas. The canvas becomes a
// CanvasTexture on the 3D device screens, so the mock matches the live HTML frame.
// Design space is fixed at 1024x2214 (phone aspect); every size below is in those units.

export const UI_W = 1024;
export const UI_H = 2214;

const C = {
  bg: '#101720',
  term: '#0A0F15',
  surface: '#161D27',
  surface2: '#202836',
  line: 'rgba(154,167,180,.16)',
  line2: 'rgba(154,167,180,.34)',
  ink: '#E8EDF2',
  muted: '#9AA7B4',
  muted2: '#6E7A87',
  amber: '#FFB224',
  amberBg: 'rgba(255,178,36,.09)',
  amberLine: 'rgba(255,178,36,.34)',
  green: '#3DD68C',
  greenBg: 'rgba(61,214,140,.08)',
  greenLine: 'rgba(61,214,140,.34)',
  steel: '#8AA0B5',
  onAmber: '#201300'
};

const SANS = 'Inter, system-ui, sans-serif';
const MONO = '"JetBrains Mono", ui-monospace, monospace';

function rr(ctx, x, y, w, h, r) {
  const rad = Math.min(r, w / 2, h / 2);
  ctx.beginPath();
  ctx.moveTo(x + rad, y);
  ctx.lineTo(x + w - rad, y);
  ctx.quadraticCurveTo(x + w, y, x + w, y + rad);
  ctx.lineTo(x + w, y + h - rad);
  ctx.quadraticCurveTo(x + w, y + h, x + w - rad, y + h);
  ctx.lineTo(x + rad, y + h);
  ctx.quadraticCurveTo(x, y + h, x, y + h - rad);
  ctx.lineTo(x, y + rad);
  ctx.quadraticCurveTo(x, y, x + rad, y);
  ctx.closePath();
}

function font(o) {
  const weight = o.weight || 400;
  return weight + ' ' + (o.size || 32) + 'px ' + (o.mono ? MONO : SANS);
}

function trackedWidth(ctx, str, tracking) {
  let w = 0;
  for (const ch of str) w += ctx.measureText(ch).width + tracking;
  return w - tracking;
}

// Draws one line of text; returns the x just past the glyphs.
function txt(ctx, str, x, y, o) {
  o = o || {};
  ctx.font = font(o);
  ctx.fillStyle = o.color || C.ink;
  ctx.textBaseline = o.baseline || 'alphabetic';
  if (o.tracking) {
    let cx = x;
    if (o.align === 'center' || o.align === 'right') {
      const w = trackedWidth(ctx, str, o.tracking);
      cx = o.align === 'center' ? x - w / 2 : x - w;
    }
    ctx.textAlign = 'left';
    for (const ch of str) {
      ctx.fillText(ch, cx, y);
      cx += ctx.measureText(ch).width + o.tracking;
    }
    return cx - o.tracking;
  }
  ctx.textAlign = o.align || 'left';
  ctx.fillText(str, x, y);
  return x + ctx.measureText(str).width;
}

// Wraps text into lines that fit maxW at the given font.
function wrap(ctx, str, maxW, o) {
  ctx.font = font(o);
  const out = [];
  let line = '';
  for (const word of str.split(' ')) {
    const next = line ? line + ' ' + word : word;
    if (ctx.measureText(next).width > maxW && line) {
      out.push(line);
      line = word;
    } else {
      line = next;
    }
  }
  if (line) out.push(line);
  return out;
}

function mark(ctx, x, y, glyph, tone) {
  rr(ctx, x, y, 96, 96, 24);
  ctx.fillStyle = tone === 'amber' ? C.amber : C.surface2;
  ctx.fill();
  txt(ctx, glyph, x + 48, y + 64, {
    size: glyph.length > 1 ? 38 : 46, mono: glyph.length > 1, weight: 700,
    color: tone === 'amber' ? C.onAmber : C.amber, align: 'center'
  });
}

function chip(ctx, str, x, y, color) {
  ctx.font = font({ size: 26, mono: true });
  const w = ctx.measureText(str).width + 52;
  rr(ctx, x - w, y, w, 52, 26);
  ctx.strokeStyle = C.line2;
  ctx.lineWidth = 2;
  ctx.stroke();
  txt(ctx, str, x - w / 2, y + 35, { size: 26, mono: true, color: color || C.muted, align: 'center', tracking: 1 });
}

function statusBar(ctx) {
  txt(ctx, '9:41', 56, 96, { size: 32, mono: true, weight: 500, color: C.ink });
  const bx = 862, by = 74, bh = 30;
  rr(ctx, bx, by, 92, bh, 8);
  ctx.strokeStyle = C.line2;
  ctx.lineWidth = 2;
  ctx.stroke();
  rr(ctx, bx + 6, by + 6, 58, bh - 12, 4);
  ctx.fillStyle = C.green;
  ctx.fill();
  for (let i = 0; i < 4; i++) {
    const h = 8 + i * 6;
    rr(ctx, 764 + i * 18, by + bh - h, 10, h, 2);
    ctx.fillStyle = i < 3 ? C.ink : C.muted2;
    ctx.fill();
  }
}

function topBar(ctx, o) {
  rr(ctx, 0, 132, UI_W, 200, 0);
  ctx.fillStyle = C.surface;
  ctx.fill();
  ctx.fillStyle = C.line;
  ctx.fillRect(0, 331, UI_W, 2);
  mark(ctx, 56, 184, o.glyph, o.tone);
  txt(ctx, o.title, 176, 224, { size: 46, weight: 600, color: C.ink });
  txt(ctx, o.sub, 176, 268, { size: 28, mono: true, color: C.muted2 });
  chip(ctx, o.chip, UI_W - 52, 206, o.chipColor);
}

function homeBar(ctx) {
  rr(ctx, UI_W / 2 - 150, UI_H - 96, 300, 10, 5);
  ctx.fillStyle = '#2A333F';
  ctx.fill();
}

function composer(ctx) {
  txt(ctx, 'ctx 42%', 56, UI_H - 396, { size: 26, mono: true, color: C.muted2 });
  txt(ctx, '·  phiên 3', 172, UI_H - 396, { size: 26, mono: true, color: C.muted2 });
  txt(ctx, 'claude-sonnet-4-6', UI_W - 56, UI_H - 396, { size: 26, mono: true, color: C.muted, align: 'right' });
  rr(ctx, 56, UI_H - 356, UI_W - 112, 176, 28);
  ctx.fillStyle = C.surface;
  ctx.fill();
  ctx.strokeStyle = C.line2;
  ctx.lineWidth = 2;
  ctx.stroke();
  txt(ctx, 'Nhắn cho agent…', 92, UI_H - 262, { size: 32, mono: true, color: C.muted2 });
  rr(ctx, UI_W - 232, UI_H - 334, 116, 116, 24);
  ctx.fillStyle = C.amber;
  ctx.fill();
  txt(ctx, '↑', UI_W - 174, UI_H - 268, { size: 56, weight: 700, color: C.onAmber, align: 'center' });
}

// The diff the agent is working on: the one fragment a coding tool has to show.
function diffCard(ctx, y, opts) {
  const o = opts || {};
  const line = o.line || 40;
  const label = o.label || 28;
  const list = o.list || [
    '@Entity(tableName = "bookings")',
    '@Dao interface BookingDao {',
    '  suspend fun insert(b: Booking)',
    '  @Query("SELECT * FROM bookings")',
    '  fun observeAll(): Flow<List<Booking>>'
  ];
  const h = 74 + list.length * line + 20;
  rr(ctx, 56, y, UI_W - 112, h, 24);
  ctx.fillStyle = C.surface2;
  ctx.fill();
  ctx.strokeStyle = C.line;
  ctx.lineWidth = 2;
  ctx.stroke();
  ctx.fillStyle = C.green;
  ctx.fillRect(56, y + 18, 8, h - 36);
  txt(ctx, o.file || 'BookingScreen.kt', 96, y + 52, { size: label, mono: true, color: C.ink });
  txt(ctx, '−0', UI_W - 96, y + 52, { size: label, mono: true, color: C.muted2, align: 'right' });
  txt(ctx, '+184', UI_W - 190, y + 52, { size: label, mono: true, color: C.green, align: 'right' });
  list.forEach((body, i) => {
    const ly = y + 84 + i * line;
    txt(ctx, '+', 96, ly, { size: label, mono: true, color: C.green });
    txt(ctx, body, 128, ly, { size: label, mono: true, color: C.muted });
  });
  return h;
}

// The turn currently running, with the stop control the app shows while it streams.
function runStrip(ctx, y, label, opts) {
  const o = opts || {};
  const size = o.size || 32;
  const h = o.h || 92;
  const pad = 36;
  rr(ctx, 56, y, UI_W - 112, h, 24);
  ctx.fillStyle = C.amberBg;
  ctx.fill();
  ctx.strokeStyle = C.amberLine;
  ctx.lineWidth = 2;
  ctx.stroke();
  rr(ctx, 56 + pad, y + (h - size) / 2, size, size, 8);
  ctx.fillStyle = C.amber;
  ctx.fill();
  txt(ctx, label, 56 + pad + size + 24, y + h * 0.65, { size, mono: true, color: C.muted });
  txt(ctx, 'dừng', UI_W - 56 - pad, y + h * 0.65, { size, mono: true, color: C.steel, align: 'right' });
}

// ---- screens ------------------------------------------------------------

function chat(ctx) {
  statusBar(ctx);
  topBar(ctx, { glyph: 'MT', tone: 'amber', title: 'app-quan-cafe', sub: 'Claude Code · claude-sonnet-4-6', chip: 'ANVIL', chipColor: C.amber });

  let y = 400;
  rr(ctx, 292, y, UI_W - 348, 132, 26);
  ctx.fillStyle = C.amberBg;
  ctx.fill();
  ctx.strokeStyle = C.amberLine;
  ctx.lineWidth = 2;
  ctx.stroke();
  txt(ctx, 'BẠN', UI_W - 84, y + 44, { size: 24, mono: true, color: C.muted2, align: 'right', tracking: 2 });
  txt(ctx, 'Thêm màn hình đặt bàn cho app', 320, y + 92, { size: 38, color: C.ink });
  txt(ctx, 'quán cà phê, lưu bằng Room.', 320, y + 132, { size: 38, color: C.ink });

  y += 176;
  const bh = 420;
  rr(ctx, 56, y, UI_W - 172, bh, 26);
  ctx.fillStyle = C.surface;
  ctx.fill();
  ctx.fillRect(56, y, 8, bh);
  txt(ctx, 'CLAUDE CODE', 96, y + 48, { size: 24, mono: true, color: C.amber, tracking: 2 });
  txt(ctx, 'Xong. Bảng đặt bàn nằm ở', 96, y + 100, { size: 38, color: C.ink });
  txt(ctx, 'BookingScreen, dữ liệu qua', 96, y + 140, { size: 38, color: C.ink });
  txt(ctx, 'Room và chạy được offline.', 96, y + 180, { size: 38, color: C.ink });
  rr(ctx, 96, y + 216, UI_W - 300, 74, 14);
  ctx.fillStyle = C.surface2;
  ctx.fill();
  txt(ctx, '▸ Write app/src/main/…/BookingScreen.kt', 120, y + 264, { size: 28, mono: true, color: C.muted });
  txt(ctx, '+184', UI_W - 220, y + 264, { size: 28, mono: true, color: C.green });
  txt(ctx, '↓ 12.480 · ↑ 1.036 · cache 8.192 · 3,2s', 96, y + 348, { size: 28, mono: true, color: C.muted2 });
  txt(ctx, 'xem chi tiết', 96, y + 392, { size: 28, mono: true, color: C.steel });

  y += bh + 40;
  rr(ctx, 56, y, UI_W - 112, 132, 26);
  ctx.fillStyle = C.amberBg;
  ctx.fill();
  ctx.strokeStyle = C.amberLine;
  ctx.lineWidth = 2;
  ctx.stroke();
  txt(ctx, 'CẦN PHÊ DUYỆT', 96, y + 44, { size: 24, mono: true, color: C.amber, tracking: 2 });
  txt(ctx, 'Bash · ./gradlew assembleRelease', 96, y + 94, { size: 30, mono: true, color: C.ink });

  diffCard(ctx, 1204, { line: 46, label: 30 });
  runStrip(ctx, 1648, 'Đang chạy · Write · 3,2s');
  composer(ctx);
  homeBar(ctx);
}

function terminal(ctx) {
  statusBar(ctx);
  topBar(ctx, { glyph: '>_', tone: 'dark', title: 'ubuntu@mt-devkit', sub: '~/app-quan-cafe · zsh', chip: 'PROOT', chipColor: C.steel });

  rr(ctx, 0, 333, UI_W, UI_H - 333 - 380, 0);
  ctx.fillStyle = C.term;
  ctx.fill();

  const lines = [
    ['$ ', 'npm run dev', C.ink, C.amber],
    ['', 'VITE v5.4.11  ready in 412 ms', C.muted, null],
    ['', '➜  Local:  http://localhost:5173/', C.steel, null],
    ['', '', C.muted, null],
    ['$ ', 'git status', C.ink, C.amber],
    ['', 'On branch main · 4 files changed, 212 insertions(+)', C.green, null],
    ['', '', C.muted, null],
    ['$ ', './gradlew assembleDebug', C.ink, C.amber],
    ['', '> Task :app:compileDebugKotlin', C.muted2, null],
    ['', '> Task :app:packageDebug', C.muted2, null],
    ['', 'BUILD SUCCESSFUL in 1m 24s', C.green, null],
    ['', '', C.muted, null],
    ['$ ', './scripts/make-update-json.py', C.ink, C.amber],
    ['', 'wrote docs/mt-devkit-update.json · versionCode 18', C.muted, null],
    ['', '', C.muted, null]
  ];
  let y = 424;
  for (const [pre, body, color, preColor] of lines) {
    if (pre) txt(ctx, pre, 56, y, { size: 32, mono: true, color: preColor, weight: 500 });
    if (body) txt(ctx, body, 56 + (pre ? 46 : 0), y, { size: 32, mono: true, color });
    y += 56;
  }
  txt(ctx, '~/app-quan-cafe $ ', 56, y, { size: 32, mono: true, color: C.amber, weight: 500 });
  rr(ctx, 372, y - 30, 22, 38, 2);
  ctx.fillStyle = C.amber;
  ctx.fill();

  const barY = UI_H - 380;
  rr(ctx, 0, barY, UI_W, 380, 0);
  ctx.fillStyle = C.surface;
  ctx.fill();
  ctx.fillRect(0, barY, UI_W, 2);
  ctx.fillStyle = C.line;
  txt(ctx, 'PHÍM PHỤ · TUỲ CHỈNH TRONG CÀI ĐẶT', 56, barY + 62, { size: 24, mono: true, color: C.muted2, tracking: 2 });
  const keys = ['ESC', 'TAB', 'CTRL', 'ALT', '↑', '↓', '←', '→'];
  keys.forEach((k, i) => {
    const x = 56 + i * 116;
    rr(ctx, x, barY + 100, 100, 96, 18);
    ctx.fillStyle = C.surface2;
    ctx.fill();
    ctx.strokeStyle = C.line;
    ctx.lineWidth = 2;
    ctx.stroke();
    txt(ctx, k, x + 50, barY + 160, { size: 30, mono: true, color: C.muted, align: 'center' });
  });
  txt(ctx, 'Phiên dự án', 56, barY + 280, { size: 30, mono: true, color: C.ink });
  txt(ctx, '· phiên nhanh', 216, barY + 280, { size: 30, mono: true, color: C.muted2 });
  homeBar(ctx);
}

function build(ctx) {
  statusBar(ctx);
  topBar(ctx, { glyph: 'APK', tone: 'dark', title: 'AndroidBuildSupport', sub: 'release · assembleRelease', chip: 'GRADLE', chipColor: C.green });

  let y = 396;
  txt(ctx, 'ARM64-V8A · 8 TÁC VỤ', 56, y, { size: 24, mono: true, color: C.muted2, tracking: 2 });
  y += 56;
  const tasks = [
    ':app:compileReleaseKotlin',
    ':app:mergeReleaseResources',
    ':app:minifyReleaseWithR8',
    ':app:packageRelease',
    'signRelease · keystore'
  ];
  for (const t of tasks) {
    txt(ctx, t, 56, y + 40, { size: 30, mono: true, color: C.ink });
    txt(ctx, 'xong', UI_W - 56, y + 40, { size: 28, mono: true, color: C.green, align: 'right' });
    rr(ctx, 56, y + 66, UI_W - 112, 6, 3);
    ctx.fillStyle = 'rgba(154,167,180,.14)';
    ctx.fill();
    rr(ctx, 56, y + 66, UI_W - 112, 6, 3);
    ctx.fillStyle = C.amber;
    ctx.fill();
    y += 108;
  }

  y += 8;
  rr(ctx, 56, y, UI_W - 112, 236, 24);
  ctx.fillStyle = C.greenBg;
  ctx.fill();
  ctx.strokeStyle = C.greenLine;
  ctx.lineWidth = 2;
  ctx.stroke();
  txt(ctx, 'BUILD SUCCESSFUL', 96, y + 104, { size: 54, weight: 700, color: C.green });
  txt(ctx, '1m 24s · assembleRelease · arm64-v8a', 96, y + 168, { size: 30, mono: true, color: C.muted });

  y += 276;
  rr(ctx, 56, y, UI_W - 112, 300, 24);
  ctx.fillStyle = C.surface2;
  ctx.fill();
  ctx.strokeStyle = C.line;
  ctx.lineWidth = 2;
  ctx.stroke();
  txt(ctx, 'APK', 96, y + 56, { size: 24, mono: true, color: C.muted2, tracking: 2 });
  txt(ctx, 'mt-devkit-online.apk', 96, y + 116, { size: 40, weight: 600, color: C.ink });
  txt(ctx, '47,3 MB · 17/12/2026', 96, y + 176, { size: 30, mono: true, color: C.muted });
  txt(ctx, 'sha256 cc1fc5b5…bef7ae27', 96, y + 226, { size: 28, mono: true, color: C.muted2 });
  txt(ctx, 'khớp bản phát hành', UI_W - 96, y + 226, { size: 28, mono: true, color: C.green, align: 'right' });

  y += 340;
  rr(ctx, 56, y, UI_W - 112, 132, 24);
  ctx.fillStyle = C.amber;
  ctx.fill();
  txt(ctx, 'Cài thử trên máy này', UI_W / 2, y + 84, { size: 38, weight: 600, color: C.onAmber, align: 'center' });
  homeBar(ctx);
}

// Hero screen: the same chat as the live app frame, drawn large so it still reads
// when the phone only occupies a few hundred pixels of the page.
function hero(ctx) {
  const grad = ctx.createLinearGradient(0, 0, 0, UI_H);
  grad.addColorStop(0, '#1A2434');
  grad.addColorStop(0.3, C.bg);
  grad.addColorStop(1, '#0B1017');
  ctx.fillStyle = grad;
  ctx.fillRect(0, 0, UI_W, UI_H);

  txt(ctx, '9:41', 68, 110, { size: 46, mono: true, weight: 500, color: C.ink });
  const bx = 848, by = 84, bh = 34;
  rr(ctx, bx, by, 108, bh, 10);
  ctx.strokeStyle = C.line2;
  ctx.lineWidth = 3;
  ctx.stroke();
  rr(ctx, bx + 8, by + 8, 68, bh - 16, 5);
  ctx.fillStyle = C.green;
  ctx.fill();
  for (let i = 0; i < 4; i++) {
    const h = 10 + i * 7;
    rr(ctx, 728 + i * 22, by + bh - h, 13, h, 3);
    ctx.fillStyle = i < 3 ? C.ink : C.muted2;
    ctx.fill();
  }

  rr(ctx, 0, 148, UI_W, 268, 0);
  ctx.fillStyle = C.surface;
  ctx.fill();
  ctx.fillStyle = C.line;
  ctx.fillRect(0, 415, UI_W, 3);
  rr(ctx, 60, 214, 132, 132, 32);
  ctx.fillStyle = C.amber;
  ctx.fill();
  txt(ctx, 'MT', 126, 306, { size: 52, mono: true, weight: 700, color: C.onAmber, align: 'center' });
  txt(ctx, 'app-quan-cafe', 224, 272, { size: 60, weight: 600, color: C.ink });
  txt(ctx, 'Claude Code · claude-sonnet-4-6', 224, 322, { size: 36, mono: true, color: C.muted2 });
  chip(ctx, 'ANVIL', UI_W - 60, 250, C.amber);

  let y = 470;
  rr(ctx, 236, y, UI_W - 300, 196, 34);
  ctx.fillStyle = C.amberBg;
  ctx.fill();
  ctx.strokeStyle = C.amberLine;
  ctx.lineWidth = 3;
  ctx.stroke();
  txt(ctx, 'BẠN', UI_W - 92, y + 56, { size: 30, mono: true, color: C.muted2, align: 'right', tracking: 3 });
  txt(ctx, 'Thêm màn hình đặt bàn', 288, y + 126, { size: 54, color: C.ink });
  txt(ctx, 'cho app quán cà phê.', 288, y + 182, { size: 54, color: C.ink });

  y = 706;
  const abh = 580;
  rr(ctx, 60, y, UI_W - 190, abh, 34);
  ctx.fillStyle = C.surface;
  ctx.fill();
  ctx.fillStyle = C.amber;
  ctx.fillRect(60, y + 26, 10, abh - 52);
  txt(ctx, 'CLAUDE CODE', 108, y + 66, { size: 30, mono: true, color: C.amber, tracking: 3 });
  txt(ctx, 'Xong. Bảng đặt bàn nằm ở', 108, y + 148, { size: 54, color: C.ink });
  txt(ctx, 'BookingScreen, dữ liệu qua', 108, y + 210, { size: 54, color: C.ink });
  txt(ctx, 'Room và chạy được offline.', 108, y + 272, { size: 54, color: C.ink });
  rr(ctx, 108, y + 322, UI_W - 330, 104, 20);
  ctx.fillStyle = C.surface2;
  ctx.fill();
  txt(ctx, '▸ Write …/BookingScreen.kt', 136, y + 390, { size: 40, mono: true, color: C.muted });
  txt(ctx, '+184', UI_W - 250, y + 390, { size: 40, mono: true, color: C.green });
  txt(ctx, '↓ 12.480 · ↑ 1.036 · cache 8.192', 108, y + 490, { size: 36, mono: true, color: C.muted2 });
  txt(ctx, '3,2s · 2 lượt sửa file', 108, y + 540, { size: 36, mono: true, color: C.muted2 });

  y = 1310;
  rr(ctx, 60, y, UI_W - 120, 300, 34);
  ctx.fillStyle = C.amberBg;
  ctx.fill();
  ctx.strokeStyle = C.amberLine;
  ctx.lineWidth = 3;
  ctx.stroke();
  txt(ctx, 'CẦN PHÊ DUYỆT', 108, y + 60, { size: 30, mono: true, color: C.amber, tracking: 3 });
  txt(ctx, 'Bash · ./gradlew assembleRelease', 108, y + 132, { size: 40, mono: true, color: C.ink });
  rr(ctx, 108, y + 180, 380, 96, 24);
  ctx.fillStyle = C.amber;
  ctx.fill();
  txt(ctx, 'Cho phép', 298, y + 244, { size: 42, weight: 600, color: C.onAmber, align: 'center' });
  rr(ctx, 508, y + 180, 380, 96, 24);
  ctx.strokeStyle = C.line2;
  ctx.lineWidth = 3;
  ctx.stroke();
  txt(ctx, 'Từ chối', 698, y + 244, { size: 42, weight: 600, color: C.muted, align: 'center' });

  runStrip(ctx, 1640, 'Đang chạy · Write', { size: 36, h: 100 });

  txt(ctx, 'ctx 42%', 68, UI_H - 430, { size: 36, mono: true, color: C.muted2 });
  txt(ctx, '· phiên 3', 234, UI_H - 430, { size: 36, mono: true, color: C.muted2 });
  txt(ctx, 'claude-sonnet-4-6', UI_W - 68, UI_H - 430, { size: 36, mono: true, color: C.muted, align: 'right' });
  rr(ctx, 60, UI_H - 384, UI_W - 120, 216, 34);
  ctx.fillStyle = C.surface;
  ctx.fill();
  ctx.strokeStyle = C.line2;
  ctx.lineWidth = 3;
  ctx.stroke();
  txt(ctx, 'Nhắn cho agent…', 104, UI_H - 262, { size: 44, mono: true, color: C.muted2 });
  rr(ctx, UI_W - 268, UI_H - 356, 148, 148, 30);
  ctx.fillStyle = C.amber;
  ctx.fill();
  txt(ctx, '↑', UI_W - 194, UI_H - 262, { size: 72, weight: 700, color: C.onAmber, align: 'center' });
  homeBar(ctx);
}

export function paintScreen(ctx, kind) {
  ctx.clearRect(0, 0, UI_W, UI_H);
  rr(ctx, 0, 0, UI_W, UI_H, 0);
  ctx.fillStyle = kind === 'terminal' ? C.term : C.bg;
  ctx.fill();
  if (kind === 'hero') hero(ctx);
  else if (kind === 'terminal') terminal(ctx);
  else if (kind === 'build') build(ctx);
  else chat(ctx);
}
