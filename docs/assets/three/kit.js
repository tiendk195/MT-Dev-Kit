// Shared 3D kit: renderer + image-based lighting, the phone slab both scenes use,
// and the lit stage (floor glow, contact shadow) the object stands on.

import * as THREE from 'three';
import { RoomEnvironment } from 'three/addons/environments/RoomEnvironment.js';
import { UI_W, UI_H, paintScreen } from './ui.js';

const slabMeta = { w: 2.06, h: 4.36, r: 0.30, depth: 0.24, bevel: 0.036 };
const screenMeta = { w: 1.84, h: 3.98 };
const faceZ = slabMeta.depth / 2;
// With a bevel the outermost front face sits one bevel thickness further out, so
// the screen stack has to clear it or the body hides the display.
const frontZ = faceZ + slabMeta.bevel;

let slabGeometry = null;
let envTexture = null;
let floorTex = null;
let shadowTex = null;
let sheenTex = null;
const screens = new Map();

export function hasWebGL() {
  try {
    const canvas = document.createElement('canvas');
    return !!(window.WebGL2RenderingContext && (canvas.getContext('webgl2') || canvas.getContext('webgl')));
  } catch (e) {
    return false;
  }
}

// RoomEnvironment through PMREM: metals reflect a room instead of rendering black.
export function applyEnvironment(renderer, scene) {
  if (!envTexture) {
    const room = new RoomEnvironment();
    const pmrem = new THREE.PMREMGenerator(renderer);
    envTexture = pmrem.fromScene(room, 0.04).texture;
    pmrem.dispose();
    room.traverse((node) => {
      if (node.geometry) node.geometry.dispose();
      if (node.material) {
        const list = Array.isArray(node.material) ? node.material : [node.material];
        list.forEach((m) => m.dispose());
      }
    });
  }
  scene.environment = envTexture;
  if ('environmentIntensity' in scene) scene.environmentIntensity = 0.9;
  return envTexture;
}

// Product lighting for the dark ANVIL stage: a warm key from the front left (the
// side face the camera sees), a cool rim behind the right shoulder to carve the
// edge, a soft front fill and an amber bounce from under the floor.
export function applyProductLights(scene, opts) {
  const o = opts || {};
  scene.add(new THREE.HemisphereLight(0x8aa0b5, 0x0b0e12, 0.5));

  const key = new THREE.DirectionalLight(0xfff2dd, o.key || 2.4);
  key.position.set(-3.4, 4.2, 4.4);
  scene.add(key);

  const rim = new THREE.DirectionalLight(0xa9bed2, o.rim || 2);
  rim.position.set(4.2, 1.4, -3);
  scene.add(rim);

  const fill = new THREE.DirectionalLight(0xdfe8f2, o.fill || 0.45);
  fill.position.set(1.2, 1, 5.5);
  scene.add(fill);

  const under = new THREE.PointLight(0xffb224, o.under == null ? 14 : o.under, 14, 2);
  under.position.set(0.2, -1.9, 2.2);
  scene.add(under);

  return { key, rim, fill, under };
}

export function screenTexture(kind) {
  if (screens.has(kind)) return screens.get(kind).texture;
  const canvas = document.createElement('canvas');
  canvas.width = UI_W;
  canvas.height = UI_H;
  paintScreen(canvas.getContext('2d'), kind);
  const texture = new THREE.CanvasTexture(canvas);
  texture.colorSpace = THREE.SRGBColorSpace;
  texture.anisotropy = 4;
  screens.set(kind, { canvas, texture, kind });
  return texture;
}

// Screens are painted at boot; repaint once the web fonts land so the mock uses Inter.
export function repaintScreens() {
  screens.forEach((entry) => {
    paintScreen(entry.canvas.getContext('2d'), entry.kind);
    entry.texture.needsUpdate = true;
  });
}

function roundedRectShape(w, h, r) {
  const x = -w / 2;
  const y = -h / 2;
  const shape = new THREE.Shape();
  shape.moveTo(x + r, y);
  shape.lineTo(x + w - r, y);
  shape.quadraticCurveTo(x + w, y, x + w, y + r);
  shape.lineTo(x + w, y + h - r);
  shape.quadraticCurveTo(x + w, y + h, x + w - r, y + h);
  shape.lineTo(x + r, y + h);
  shape.quadraticCurveTo(x, y + h, x, y + h - r);
  shape.lineTo(x, y + r);
  shape.quadraticCurveTo(x, y, x + r, y);
  return shape;
}

function radialTexture(size, stops) {
  const canvas = document.createElement('canvas');
  canvas.width = size;
  canvas.height = size;
  const ctx = canvas.getContext('2d');
  const g = ctx.createRadialGradient(size / 2, size / 2, 0, size / 2, size / 2, size / 2);
  stops.forEach(([at, color]) => g.addColorStop(at, color));
  ctx.fillStyle = g;
  ctx.fillRect(0, 0, size, size);
  const texture = new THREE.CanvasTexture(canvas);
  texture.colorSpace = THREE.SRGBColorSpace;
  return texture;
}

// Amber stage glow with a hairline grid that dissolves at the edges.
export function floorTexture() {
  if (floorTex) return floorTex;
  const size = 1024;
  const canvas = document.createElement('canvas');
  canvas.width = size;
  canvas.height = size;
  const ctx = canvas.getContext('2d');
  const glow = ctx.createRadialGradient(size / 2, size / 2, 0, size / 2, size / 2, size / 2);
  glow.addColorStop(0, 'rgba(255,178,36,.30)');
  glow.addColorStop(0.28, 'rgba(255,150,40,.13)');
  glow.addColorStop(0.62, 'rgba(120,120,140,.04)');
  glow.addColorStop(1, 'rgba(0,0,0,0)');
  ctx.fillStyle = glow;
  ctx.fillRect(0, 0, size, size);

  ctx.strokeStyle = 'rgba(200,214,228,.22)';
  ctx.lineWidth = 2;
  const step = size / 16;
  for (let i = 1; i < 16; i++) {
    ctx.beginPath();
    ctx.moveTo(i * step, 0);
    ctx.lineTo(i * step, size);
    ctx.moveTo(0, i * step);
    ctx.lineTo(size, i * step);
    ctx.stroke();
  }

  ctx.globalCompositeOperation = 'destination-in';
  const mask = ctx.createRadialGradient(size / 2, size / 2, 0, size / 2, size / 2, size / 2);
  mask.addColorStop(0, 'rgba(255,255,255,1)');
  mask.addColorStop(0.42, 'rgba(255,255,255,.55)');
  mask.addColorStop(0.78, 'rgba(255,255,255,.06)');
  mask.addColorStop(1, 'rgba(255,255,255,0)');
  ctx.fillStyle = mask;
  ctx.fillRect(0, 0, size, size);
  ctx.globalCompositeOperation = 'source-over';

  floorTex = new THREE.CanvasTexture(canvas);
  floorTex.colorSpace = THREE.SRGBColorSpace;
  return floorTex;
}

export function shadowTextureMap() {
  if (!shadowTex) {
    shadowTex = radialTexture(256, [
      [0, 'rgba(0,0,0,.62)'],
      [0.45, 'rgba(0,0,0,.30)'],
      [1, 'rgba(0,0,0,0)']
    ]);
  }
  return shadowTex;
}

// A soft diagonal sheen laid over the screen so the glass reads as glass.
function sheenTextureMap() {
  if (sheenTex) return sheenTex;
  const canvas = document.createElement('canvas');
  canvas.width = 256;
  canvas.height = 512;
  const ctx = canvas.getContext('2d');
  const g = ctx.createLinearGradient(0, 0, 256, 512);
  g.addColorStop(0, 'rgba(255,255,255,.20)');
  g.addColorStop(0.22, 'rgba(255,255,255,.05)');
  g.addColorStop(0.42, 'rgba(255,255,255,0)');
  g.addColorStop(0.72, 'rgba(255,255,255,0)');
  g.addColorStop(1, 'rgba(255,255,255,.07)');
  ctx.fillStyle = g;
  ctx.fillRect(0, 0, 256, 512);
  sheenTex = new THREE.CanvasTexture(canvas);
  sheenTex.colorSpace = THREE.SRGBColorSpace;
  return sheenTex;
}

// A graphite phone: extruded body, milled side buttons, amber screen bezel and the
// app UI painting on the front face under a sheen of glass.
export function createDevice(kind) {
  if (!slabGeometry) {
    const geometry = new THREE.ExtrudeGeometry(roundedRectShape(slabMeta.w, slabMeta.h, slabMeta.r), {
      depth: slabMeta.depth,
      bevelEnabled: true,
      bevelThickness: slabMeta.bevel,
      bevelSize: slabMeta.bevel,
      bevelSegments: 4,
      curveSegments: 16
    });
    geometry.translate(0, 0, -faceZ);
    slabGeometry = geometry;
  }

  const group = new THREE.Group();

  const bodyMat = new THREE.MeshStandardMaterial({
    color: 0x4d5867,
    metalness: 0.3,
    roughness: 0.46,
    envMapIntensity: 1.1
  });
  group.add(new THREE.Mesh(slabGeometry, bodyMat));

  const buttonMat = new THREE.MeshStandardMaterial({
    color: 0x39424f,
    metalness: 0.7,
    roughness: 0.26,
    envMapIntensity: 1.35
  });
  const button = new THREE.BoxGeometry(0.036, 0.46, 0.1);
  const power = new THREE.Mesh(button, buttonMat);
  power.position.set(slabMeta.w / 2 + 0.012, 0.62, 0);
  group.add(power);
  const vol = new THREE.BoxGeometry(0.032, 0.3, 0.09);
  [-0.34, -0.02].forEach((y) => {
    const mesh = new THREE.Mesh(vol, buttonMat);
    mesh.position.set(-slabMeta.w / 2 - 0.01, y, 0);
    group.add(mesh);
  });

  const screenMat = new THREE.MeshBasicMaterial({
    map: screenTexture(kind),
    toneMapped: false,
    fog: false,
    transparent: true
  });
  const screen = new THREE.Mesh(new THREE.PlaneGeometry(screenMeta.w, screenMeta.h), screenMat);
  screen.position.z = frontZ + 0.0015;
  group.add(screen);

  const bezelPoints = roundedRectShape(screenMeta.w + 0.05, screenMeta.h + 0.05, 0.26).getPoints(72);
  const bezelGeom = new THREE.BufferGeometry().setFromPoints(bezelPoints.map((p) => new THREE.Vector3(p.x, p.y, frontZ + 0.0035)));
  const bezel = new THREE.LineLoop(bezelGeom, new THREE.LineBasicMaterial({ color: 0xffb224, transparent: true, opacity: 0.42, toneMapped: false }));
  group.add(bezel);

  const sheenMat = new THREE.MeshBasicMaterial({
    map: sheenTextureMap(),
    transparent: true,
    opacity: 0.75,
    depthWrite: false,
    fog: false,
    toneMapped: false
  });
  const sheen = new THREE.Mesh(new THREE.PlaneGeometry(screenMeta.w, screenMeta.h), sheenMat);
  sheen.position.z = frontZ + 0.0055;
  group.add(sheen);

  group.userData = { bodyMat, screenMat, sheenMat, buttonMat, power };

  // o: 1 when the slab is the active one on screen, lower while it slides away.
  group.userData.fade = (o) => {
    bodyMat.opacity = o;
    bodyMat.transparent = o < 1;
    buttonMat.opacity = o;
    buttonMat.transparent = o < 1;
    screenMat.opacity = o;
    sheenMat.opacity = 0.75 * o;
    bezel.material.opacity = 0.42 * o;
  };

  return group;
}

// The lit stage: additive amber floor and a soft contact shadow under the object.
export function createStage(opts) {
  opts = opts || {};
  const stage = new THREE.Group();

  const floorMat = new THREE.MeshBasicMaterial({
    map: floorTexture(),
    transparent: true,
    depthWrite: false,
    blending: THREE.AdditiveBlending,
    fog: false,
    opacity: opts.floorOpacity === undefined ? 0.9 : opts.floorOpacity
  });
  const floor = new THREE.Mesh(new THREE.PlaneGeometry(opts.floorSize || 17, opts.floorSize || 17), floorMat);
  floor.rotation.x = -Math.PI / 2;
  floor.position.y = opts.floorY === undefined ? -2.34 : opts.floorY;
  stage.add(floor);

  const shadowMat = new THREE.MeshBasicMaterial({
    map: shadowTextureMap(),
    transparent: true,
    depthWrite: false,
    fog: false,
    opacity: 0.7
  });
  const shadow = new THREE.Mesh(new THREE.PlaneGeometry(4.6, 3.4), shadowMat);
  shadow.rotation.x = -Math.PI / 2;
  shadow.position.y = (opts.floorY === undefined ? -2.34 : opts.floorY) + 0.012;
  stage.add(shadow);

  stage.userData = { floorMat, shadowMat };
  return stage;
}

export function createRenderer(host, opts) {
  opts = opts || {};
  if (!hasWebGL()) return null;
  let renderer;
  try {
    renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true, powerPreference: 'high-performance' });
  } catch (e) {
    return null;
  }
  renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
  renderer.setClearAlpha(0);
  renderer.toneMapping = THREE.ACESFilmicToneMapping;
  renderer.toneMappingExposure = 1.15;
  renderer.outputColorSpace = THREE.SRGBColorSpace;
  renderer.domElement.setAttribute('aria-hidden', 'true');
  if (opts.className) renderer.domElement.className = opts.className;
  host.appendChild(renderer.domElement);
  return renderer;
}

export function prefersReducedMotion() {
  return window.matchMedia('(prefers-reduced-motion: reduce)').matches;
}

// Small frame timer (THREE.Clock is deprecated in r187).
export function createTimer() {
  let prev = performance.now();
  let elapsed = 0;
  return {
    tick() {
      const now = performance.now();
      const dt = Math.min((now - prev) / 1000, 0.05);
      prev = now;
      elapsed += dt;
      return { dt, elapsed };
    },
    reset() {
      prev = performance.now();
      elapsed = 0;
    }
  };
}

export { THREE };
