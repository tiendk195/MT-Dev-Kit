// Hero scene: the MT Dev Kit phone floating over an amber hairline floor, with a
// faint steel wireframe shell and drifting motes. Pointer position turns the phone.

import * as THREE from 'three';
import { createDevice, createRenderer, prefersReducedMotion } from './kit.js';

const FIT_HEIGHT = 4.7;
const FIT_WIDTH = 3.15;

export function initHero(host) {
  const renderer = createRenderer(host, { className: 'gl-canvas' });
  if (!renderer) return null;
  document.documentElement.classList.add('gl-ok');

  const reduced = prefersReducedMotion();
  const scene = new THREE.Scene();
  scene.fog = new THREE.Fog(0x0b0e12, 8, 17);

  const camera = new THREE.PerspectiveCamera(36, 1, 0.1, 60);

  scene.add(new THREE.HemisphereLight(0x8aa0b5, 0x0b0e12, 0.85));
  const key = new THREE.DirectionalLight(0xffd889, 2.3);
  key.position.set(3.2, 4.2, 4.6);
  scene.add(key);
  const rim = new THREE.DirectionalLight(0x8aa0b5, 1.6);
  rim.position.set(-4.4, 1.4, 1.6);
  scene.add(rim);
  const under = new THREE.PointLight(0xffb224, 30, 15, 2.2);
  under.position.set(0.2, -1.7, 2.4);
  scene.add(under);

  const device = createDevice('chat');
  device.rotation.y = 0.4;
  device.position.z = 0.24;
  device.scale.setScalar(0.9);

  const rig = new THREE.Group();
  rig.position.y = 0.06;
  rig.add(device);

  const pivot = new THREE.Group();
  pivot.add(rig);
  scene.add(pivot);

  const grid = new THREE.GridHelper(32, 64, 0xffb224, 0x6b7783);
  grid.position.y = -2.62;
  grid.material.transparent = true;
  grid.material.opacity = 0.13;
  grid.material.depthWrite = false;
  scene.add(grid);

  const shell = new THREE.Mesh(
    new THREE.IcosahedronGeometry(3.5, 1),
    new THREE.MeshBasicMaterial({ color: 0x8aa0b5, wireframe: true, transparent: true, opacity: 0.05 })
  );
  shell.position.set(1.5, 0.8, -3.4);
  scene.add(shell);

  const COUNT = 220;
  const positions = new Float32Array(COUNT * 3);
  const speed = new Float32Array(COUNT);
  for (let i = 0; i < COUNT; i++) {
    positions[i * 3] = (Math.random() - 0.5) * 9;
    positions[i * 3 + 1] = (Math.random() - 0.5) * 7;
    positions[i * 3 + 2] = (Math.random() - 0.5) * 5 - 0.4;
    speed[i] = 0.1 + Math.random() * 0.28;
  }
  const motes = new THREE.BufferGeometry();
  motes.setAttribute('position', new THREE.BufferAttribute(positions, 3));
  const motesImpl = new THREE.Points(motes, new THREE.PointsMaterial({
    color: 0xffb224, size: 0.037, transparent: true, opacity: 0.5, depthWrite: false, fog: false
  }));
  scene.add(motesImpl);

  let viewHeight = FIT_HEIGHT;
  function layout() {
    const w = host.clientWidth || 1;
    const h = host.clientHeight || 1;
    const aspect = w / h;
    viewHeight = FIT_HEIGHT;
    if (viewHeight * aspect < FIT_WIDTH) viewHeight = FIT_WIDTH / aspect;
    camera.aspect = aspect;
    camera.position.set(0, 0.08, viewHeight / (2 * Math.tan(THREE.MathUtils.degToRad(camera.fov / 2))));
    camera.updateProjectionMatrix();
    renderer.setSize(w, h, false);
  }

  const pointer = { x: 0, y: 0, tx: 0, ty: 0 };
  host.addEventListener('pointermove', (event) => {
    const rect = host.getBoundingClientRect();
    pointer.tx = (event.clientX - rect.left) / rect.width - 0.5;
    pointer.ty = (event.clientY - rect.top) / rect.height - 0.5;
  });
  host.addEventListener('pointerleave', () => {
    pointer.tx = 0;
    pointer.ty = 0;
  });

  const clock = new THREE.Clock();
  let running = false;
  let visible = true;

  function render() {
    const dt = Math.min(clock.getDelta(), 0.05);
    const t = clock.elapsedTime;

    pointer.x += (pointer.tx - pointer.x) * 0.055;
    pointer.y += (pointer.ty - pointer.y) * 0.055;
    pivot.rotation.y = pointer.x * 0.5;
    pivot.rotation.x = pointer.y * 0.2;

    rig.rotation.y = Math.sin(t * 0.26) * 0.15;
    rig.rotation.z = Math.sin(t * 0.19) * 0.02;
    rig.position.y = 0.06 + Math.sin(t * 0.5) * 0.05;

    shell.rotation.y = t * 0.04;
    shell.rotation.x = Math.sin(t * 0.07) * 0.1;
    grid.material.opacity = 0.11 + Math.sin(t * 0.4) * 0.025;

    const pos = motes.attributes.position.array;
    for (let i = 0; i < COUNT; i++) {
      pos[i * 3 + 1] += speed[i] * dt;
      if (pos[i * 3 + 1] > 3.6) pos[i * 3 + 1] = -3.6;
    }
    motes.attributes.position.needsUpdate = true;

    renderer.render(scene, camera);
  }

  function start() {
    if (running || reduced) return;
    running = true;
    clock.start();
    renderer.setAnimationLoop(render);
  }

  function stop() {
    running = false;
    renderer.setAnimationLoop(null);
  }

  layout();
  pointer.tx = 0.16;
  renderer.render(scene, camera);

  if (!reduced) {
    const io = new IntersectionObserver((entries) => {
      visible = entries[0].isIntersecting;
      if (visible && !document.hidden) start();
      else stop();
    }, { threshold: 0.01 });
    io.observe(renderer.domElement);

    document.addEventListener('visibilitychange', () => {
      if (document.hidden) stop();
      else if (visible) start();
    });
  }

  if (typeof ResizeObserver !== 'undefined') {
    new ResizeObserver(() => {
      layout();
      if (!running) renderer.render(scene, camera);
    }).observe(host);
  } else {
    window.addEventListener('resize', () => {
      layout();
      if (!running) renderer.render(scene, camera);
    });
  }

  return { renderer, layout, render };
}
