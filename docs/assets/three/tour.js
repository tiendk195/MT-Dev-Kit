// Tour scene: one long section where the phone slides past three live screens
// (chat, terminal, build) as the page scrolls. Progress comes from the section's
// own geometry, so the scene needs no scroll library of its own.

import * as THREE from 'three';
import { createDevice, createRenderer, prefersReducedMotion } from './kit.js';

const SPACING = 3.7;
const FIT_HEIGHT = 4.6;
const FIT_WIDTH = 4.0;

export function initTour(host) {
  const section = document.querySelector('#tour .tour-stage') || document.getElementById('tour');
  if (!section) return null;
  const renderer = createRenderer(host, { className: 'gl-canvas' });
  if (!renderer) return null;
  if (prefersReducedMotion()) return null;
  document.documentElement.classList.add('tour-gl');

  const scene = new THREE.Scene();
  scene.fog = new THREE.Fog(0x0b0e12, 9, 20);

  const camera = new THREE.PerspectiveCamera(38, 1, 0.1, 60);
  scene.add(new THREE.HemisphereLight(0x8aa0b5, 0x0b0e12, 0.8));
  const key = new THREE.DirectionalLight(0xffd889, 2.1);
  key.position.set(2.6, 4, 5);
  scene.add(key);
  const rim = new THREE.DirectionalLight(0x8aa0b5, 1.5);
  rim.position.set(-4, 1.2, 2);
  scene.add(rim);
  const under = new THREE.PointLight(0xffb224, 26, 14, 2.2);
  under.position.set(0, -1.9, 2.6);
  scene.add(under);

  const rail = new THREE.Group();
  scene.add(rail);

  const kinds = ['chat', 'terminal', 'build'];
  const panels = kinds.map((kind, index) => {
    const device = createDevice(kind);
    device.position.set((index - 1) * SPACING, 0, 0);
    device.scale.setScalar(0.9);
    rail.add(device);
    return device;
  });

  const grid = new THREE.GridHelper(40, 80, 0xffb224, 0x6b7783);
  grid.position.y = -2.62;
  grid.material.transparent = true;
  grid.material.opacity = 0.1;
  grid.material.depthWrite = false;
  scene.add(grid);

  const caps = Array.from(document.querySelectorAll('#tourCaps .tour-cap'));
  const dots = Array.from(document.querySelectorAll('#tourRail i'));
  let active = -1;

  function setActive(index) {
    if (index === active) return;
    active = index;
    caps.forEach((cap, i) => cap.classList.toggle('on', i === index));
    dots.forEach((dot, i) => dot.classList.toggle('on', i === index));
  }

  function layout() {
    const w = host.clientWidth || 1;
    const h = host.clientHeight || 1;
    const aspect = w / h;
    let viewHeight = FIT_HEIGHT;
    if (viewHeight * aspect < FIT_WIDTH) viewHeight = FIT_WIDTH / aspect;
    camera.aspect = aspect;
    camera.position.set(0, 0.06, viewHeight / (2 * Math.tan(THREE.MathUtils.degToRad(camera.fov / 2))));
    camera.updateProjectionMatrix();
    renderer.setSize(w, h, false);
  }

  let progress = 0;
  function measure() {
    const rect = section.getBoundingClientRect();
    const span = rect.height - window.innerHeight;
    progress = span > 0 ? Math.min(Math.max(-rect.top / span, 0), 1) : 0;
  }

  function apply() {
    rail.position.x = SPACING - progress * SPACING * 2;
    rail.position.z = -Math.sin(progress * Math.PI) * 0.4;
    rail.rotation.y = -Math.sin(progress * Math.PI) * 0.06;

    const head = progress * (panels.length - 1);
    panels.forEach((panel, index) => {
      const distance = Math.abs(index - head);
      panel.userData.fade(Math.min(Math.max(1 - (distance - 0.6) * 0.95, 0.06), 1));
      const scale = 0.9 - Math.min(distance, 2) * 0.045;
      panel.scale.setScalar(scale);
      panel.rotation.y = (index - head) * -0.18;
    });

    setActive(Math.min(Math.max(Math.round(head), 0), caps.length - 1));
  }

  const clock = new THREE.Clock();
  let running = false;
  let visible = false;

  function render() {
    const t = clock.getElapsedTime();
    rail.position.y = Math.sin(t * 0.42) * 0.045;
    rail.rotation.z = Math.sin(t * 0.21) * 0.012;
    apply();
    renderer.render(scene, camera);
  }

  function start() {
    if (running) return;
    running = true;
    clock.start();
    renderer.setAnimationLoop(render);
  }

  function stop() {
    running = false;
    renderer.setAnimationLoop(null);
  }

  function onScroll() {
    measure();
    if (!running) apply();
  }

  layout();
  measure();
  apply();
  renderer.render(scene, camera);

  window.addEventListener('scroll', onScroll, { passive: true });
  window.addEventListener('resize', () => {
    layout();
    measure();
    apply();
  });

  const io = new IntersectionObserver((entries) => {
    visible = entries[0].isIntersecting;
    if (visible && !document.hidden) start();
    else stop();
  }, { threshold: 0.01 });
  io.observe(host);

  document.addEventListener('visibilitychange', () => {
    if (document.hidden) stop();
    else if (visible) start();
  });

  if (typeof ResizeObserver !== 'undefined') {
    new ResizeObserver(() => {
      layout();
      measure();
      apply();
    }).observe(host);
  }

  return { renderer, layout, measure, apply };
}
