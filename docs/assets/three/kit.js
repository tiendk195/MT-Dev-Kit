// Shared 3D kit: renderer bootstrap, the phone slab used by both scenes, and the
// memoised CanvasTexture screens painted by ui.js.

import * as THREE from 'three';
import { UI_W, UI_H, paintScreen } from './ui.js';

const textures = new Map();
let slabGeometry = null;
const slabMeta = { w: 2.06, h: 4.36, r: 0.30, depth: 0.24, bevel: 0.035 };

export function hasWebGL() {
  try {
    const canvas = document.createElement('canvas');
    return !!(window.WebGL2RenderingContext && (canvas.getContext('webgl2') || canvas.getContext('webgl')));
  } catch (e) {
    return false;
  }
}

export function screenTexture(kind) {
  if (textures.has(kind)) return textures.get(kind);
  const canvas = document.createElement('canvas');
  canvas.width = UI_W;
  canvas.height = UI_H;
  paintScreen(canvas.getContext('2d'), kind);
  const texture = new THREE.CanvasTexture(canvas);
  texture.colorSpace = THREE.SRGBColorSpace;
  texture.anisotropy = 4;
  textures.set(kind, texture);
  return texture;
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

// A graphite phone: extruded body, amber edge lines and the UI canvas on the front face.
export function createDevice(kind) {
  if (!slabGeometry) {
    const geometry = new THREE.ExtrudeGeometry(
      roundedRectShape(slabMeta.w, slabMeta.h, slabMeta.r),
      {
        depth: slabMeta.depth,
        bevelEnabled: true,
        bevelThickness: slabMeta.bevel,
        bevelSize: slabMeta.bevel,
        bevelSegments: 3,
        curveSegments: 12
      }
    );
    geometry.translate(0, 0, -slabMeta.depth / 2);
    slabGeometry = geometry;
  }

  const group = new THREE.Group();

  const bodyMat = new THREE.MeshStandardMaterial({
    color: 0x161c25,
    metalness: 0.74,
    roughness: 0.42,
    transparent: true
  });
  const body = new THREE.Mesh(slabGeometry, bodyMat);
  group.add(body);

  const edgeMat = new THREE.LineBasicMaterial({ color: 0xffb224, transparent: true, opacity: 0.26 });
  group.add(new THREE.LineSegments(new THREE.EdgesGeometry(slabGeometry, 26), edgeMat));

  const screenMat = new THREE.MeshBasicMaterial({
    map: screenTexture(kind),
    toneMapped: false,
    fog: false,
    transparent: true
  });
  const screen = new THREE.Mesh(new THREE.PlaneGeometry(1.84, 3.98), screenMat);
  screen.position.z = slabMeta.depth / 2 + 0.004;
  group.add(screen);

  const glowMat = new THREE.MeshBasicMaterial({ color: 0xffb224, transparent: true, opacity: 0.05, side: THREE.BackSide, depthWrite: false, fog: false });
  const glow = new THREE.Mesh(new THREE.PlaneGeometry(2.4, 4.7), glowMat);
  glow.position.z = -0.2;
  group.add(glow);

  group.userData = { bodyMat, edgeMat, screenMat, glowMat };

  // o: 1 when the slab is the active one on screen, lower when it slides away.
  group.userData.fade = (o) => {
    bodyMat.opacity = 0.15 + 0.85 * o;
    screenMat.opacity = o;
    edgeMat.opacity = 0.26 * o;
    glowMat.opacity = 0.05 * o;
  };

  return group;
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
  renderer.toneMappingExposure = 1.05;
  renderer.outputColorSpace = THREE.SRGBColorSpace;
  renderer.domElement.setAttribute('aria-hidden', 'true');
  if (opts.className) renderer.domElement.className = opts.className;
  host.appendChild(renderer.domElement);
  return renderer;
}

export function prefersReducedMotion() {
  return window.matchMedia('(prefers-reduced-motion: reduce)').matches;
}

export { THREE };
