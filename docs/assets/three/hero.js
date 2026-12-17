// Hero scene: the MT Dev Kit phone standing on a lit amber floor, tilted so the
// screen reads, lit by a room environment. Pointer position turns the object.

import * as THREE from 'three';
import { applyEnvironment, applyProductLights, createDevice, createRenderer, createStage, createTimer, prefersReducedMotion } from './kit.js';

const FIT_HEIGHT = 4.95;
const FIT_WIDTH = 3.5;
const FOV = 32;

export function initHero(host) {
  const renderer = createRenderer(host, { className: 'gl-canvas' });
  if (!renderer) return null;
  document.documentElement.classList.add('gl-ok');

  const reduced = prefersReducedMotion();
  const scene = new THREE.Scene();
  scene.fog = new THREE.Fog(0x0b0e12, 9.5, 20);
  applyEnvironment(renderer, scene);

  const camera = new THREE.PerspectiveCamera(FOV, 1, 0.1, 60);

  applyProductLights(scene);

  const device = createDevice('hero');
  device.rotation.y = 0.4;
  device.rotation.x = -0.02;

  const rig = new THREE.Group();
  rig.add(device);

  const pivot = new THREE.Group();
  pivot.add(rig);
  scene.add(pivot);

  const stage = createStage({ floorY: -2.62, floorSize: 19 });
  scene.add(stage);

  const COUNT = 170;
  const positions = new Float32Array(COUNT * 3);
  const speed = new Float32Array(COUNT);
  for (let i = 0; i < COUNT; i++) {
    positions[i * 3] = (Math.random() - 0.5) * 8.5;
    positions[i * 3 + 1] = (Math.random() - 0.5) * 6.5;
    positions[i * 3 + 2] = (Math.random() - 0.5) * 4.5 - 0.3;
    speed[i] = 0.08 + Math.random() * 0.22;
  }
  const motes = new THREE.BufferGeometry();
  motes.setAttribute('position', new THREE.BufferAttribute(positions, 3));
  const motesImpl = new THREE.Points(motes, new THREE.PointsMaterial({
    color: 0xffb224, size: 0.03, transparent: true, opacity: 0.4, depthWrite: false, fog: false
  }));
  scene.add(motesImpl);

  function layout() {
    const w = host.clientWidth || 1;
    const h = host.clientHeight || 1;
    const aspect = w / h;
    let viewHeight = FIT_HEIGHT;
    if (viewHeight * aspect < FIT_WIDTH) viewHeight = FIT_WIDTH / aspect;
    camera.aspect = aspect;
    camera.position.set(0, 0.1, viewHeight / (2 * Math.tan(THREE.MathUtils.degToRad(FOV / 2))));
    camera.lookAt(0, -0.04, 0);
    camera.updateProjectionMatrix();
    renderer.setSize(w, h, false);
  }

  const pointer = { x: 0.06, y: 0, tx: 0.06, ty: 0 };
  host.addEventListener('pointermove', (event) => {
    const rect = host.getBoundingClientRect();
    pointer.tx = (event.clientX - rect.left) / rect.width - 0.5;
    pointer.ty = (event.clientY - rect.top) / rect.height - 0.5;
  });
  host.addEventListener('pointerleave', () => {
    pointer.tx = 0.06;
    pointer.ty = 0;
  });

  const timer = createTimer();
  let running = false;
  let visible = true;

  function render() {
    const { dt, elapsed } = timer.tick();

    pointer.x += (pointer.tx - pointer.x) * 0.05;
    pointer.y += (pointer.ty - pointer.y) * 0.05;
    pivot.rotation.y = pointer.x * 0.42;
    pivot.rotation.x = pointer.y * 0.16;

    rig.rotation.y = Math.sin(elapsed * 0.22) * 0.1;
    rig.rotation.z = Math.sin(elapsed * 0.17) * 0.014;
    rig.position.y = Math.sin(elapsed * 0.42) * 0.05;

    stage.userData.floorMat.opacity = 0.82 + Math.sin(elapsed * 0.32) * 0.08;

    const pos = motes.attributes.position.array;
    for (let i = 0; i < COUNT; i++) {
      pos[i * 3 + 1] += speed[i] * dt;
      if (pos[i * 3 + 1] > 3.3) pos[i * 3 + 1] = -3.3;
    }
    motes.attributes.position.needsUpdate = true;

    renderer.render(scene, camera);
  }

  function start() {
    if (running || reduced) return;
    running = true;
    timer.reset();
    renderer.setAnimationLoop(render);
  }

  function stop() {
    running = false;
    renderer.setAnimationLoop(null);
  }

  layout();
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
      renderer.render(scene, camera);
    }).observe(host);
  } else {
    window.addEventListener('resize', () => {
      layout();
      renderer.render(scene, camera);
    });
  }

  return { renderer, layout, render, scene, camera };
}
