/* MT Dev Kit site v2 motion: GSAP 3.15.1 + ScrollTrigger + Lenis 1.3.30.
   Rules from memory global/web-motion-stack: respect reduced-motion,
   fail-safe unhide (head timeout removes .js-anim), reveal once only.
   Lenis integration per Context7 docs: autoRaf:false, GSAP ticker drives raf,
   lagSmoothing(0). Horizontal agents via pinned ScrollTrigger (desktop only). */
(function () {
  'use strict';
  var reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  /* ---------- marquee: duplicate for seamless loop ---------- */
  var track = document.getElementById('mqTrack');
  if (track) track.innerHTML += track.innerHTML;

  /* ---------- workspace tabs (works even without GSAP) ---------- */
  var tabs = Array.prototype.slice.call(document.querySelectorAll('[data-tab]'));
  var panels = {};
  document.querySelectorAll('[data-panel]').forEach(function (p) { panels[p.getAttribute('data-panel')] = p; });
  var activeName = 'chat', timer = null;
  function activate(name, focus) {
    activeName = name;
    tabs.forEach(function (t) {
      var on = t.getAttribute('data-tab') === name;
      t.setAttribute('aria-selected', on ? 'true' : 'false');
      t.tabIndex = on ? 0 : -1;
      if (on && focus) t.focus();
    });
    Object.keys(panels).forEach(function (k) {
      var on = k === name;
      panels[k].classList.toggle('active', on);
      if (on) panels[k].removeAttribute('hidden'); else panels[k].setAttribute('hidden', '');
    });
    if (window.gsap && !reduced && panels[name]) {
      gsap.fromTo(panels[name].children, { autoAlpha: 0, y: 22 }, { autoAlpha: 1, y: 0, duration: .55, stagger: .08, ease: 'power2.out', overwrite: true });
    }
  }
  function stepTab(dir) {
    var i = tabs.findIndex(function (t) { return t.getAttribute('data-tab') === activeName; });
    var n = tabs[(i + dir + tabs.length) % tabs.length];
    if (n) activate(n.getAttribute('data-tab'), true);
  }
  tabs.forEach(function (t, idx) {
    t.addEventListener('click', function () { activate(t.getAttribute('data-tab')); restartAuto(); });
    t.addEventListener('keydown', function (e) {
      if (e.key === 'ArrowRight') stepTab(1);
      else if (e.key === 'ArrowLeft') stepTab(-1);
      else if (e.key === 'Home') { activate(tabs[0].getAttribute('data-tab'), true); }
      else if (e.key === 'End') { activate(tabs[tabs.length - 1].getAttribute('data-tab'), true); }
    });
  });
  function restartAuto() {
    if (timer) clearInterval(timer);
    if (reduced) return;
    timer = setInterval(function () {
      var order = ['chat', 'term', 'build'];
      activate(order[(order.indexOf(activeName) + 1) % order.length]);
    }, 4600);
  }
  var ws = document.getElementById('workspace');
  if (ws) {
    ws.addEventListener('mouseenter', function () { if (timer) clearInterval(timer); });
    ws.addEventListener('mouseleave', restartAuto);
    ws.addEventListener('focusin', function () { if (timer) clearInterval(timer); });
    ws.addEventListener('focusout', restartAuto);
  }
  restartAuto();

  /* ---------- copy SHA-256 ---------- */
  var copyBtn = document.getElementById('copyHash');
  if (copyBtn) copyBtn.addEventListener('click', function () {
    var hash = '1b6a9fac584c5efd7eaa4ebab7e6206c28b9550494b4752998ff429ec2747828';
    function done() { copyBtn.textContent = 'Đã sao chép ✓'; setTimeout(function () { copyBtn.textContent = 'Sao chép'; }, 2000); }
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(hash).then(done, done);
    } else {
      var ta = document.createElement('textarea'); ta.value = hash; document.body.appendChild(ta);
      ta.select(); try { document.execCommand('copy'); } catch (e) {} ta.remove(); done();
    }
  });

  /* ---------- everything below needs GSAP + motion allowed ---------- */
  if (reduced || !window.gsap) return;
  gsap.registerPlugin(ScrollTrigger);
  gsap.ticker.lagSmoothing(0);

  var lenis = null;
  if (window.Lenis) {
    lenis = new Lenis({ lerp: 0.1, autoRaf: false, smoothWheel: true });
    lenis.on('scroll', ScrollTrigger.update);
    gsap.ticker.add(function (time) { lenis.raf(time * 1000); });
  }

  /* anchor smooth scroll through Lenis */
  document.querySelectorAll('a[href^="#"]').forEach(function (a) {
    a.addEventListener('click', function (e) {
      var id = a.getAttribute('href');
      if (id.length < 2) return;
      var target = document.querySelector(id);
      if (!target) return;
      e.preventDefault();
      if (lenis) lenis.scrollTo(target, { offset: -84, duration: 1.15 });
      else target.scrollIntoView({ behavior: 'smooth' });
    });
  });

  /* ---------- hero entrance ---------- */
  var tl = gsap.timeline({ defaults: { ease: 'power3.out' } });
  tl.from('.h-line > span', { yPercent: 115, duration: 1.05, stagger: .12 })
    .from('.pill', { autoAlpha: 0, y: -14, duration: .5 }, '-=.7')
    .from('.lead', { autoAlpha: 0, y: 24, duration: .7 }, '-=.45')
    .from('.hero-cta .btn', { autoAlpha: 0, y: 18, stagger: .09, duration: .5 }, '-=.4')
    .from('.hero-facts span', { autoAlpha: 0, y: 12, stagger: .06, duration: .4 }, '-=.3')
    .from('#heroPhone', { autoAlpha: 0, y: 60, rotationY: -14, duration: 1.1 }, '-=.9')
    .from('[data-chip]', { autoAlpha: 0, scale: .7, y: 24, stagger: .14, duration: .55, ease: 'back.out(1.8)' }, '-=.5');
  gsap.to('#heroPhone', { y: -12, duration: 3.4, ease: 'sine.inOut', yoyo: true, repeat: -1, delay: 1.6 });
  gsap.to('[data-chip]', { y: -8, duration: 2.6, ease: 'sine.inOut', yoyo: true, repeat: -1, stagger: .5, delay: 2 });

  /* orb parallax */
  document.querySelectorAll('[data-parallax]').forEach(function (el) {
    gsap.to(el, { yPercent: parseFloat(el.getAttribute('data-parallax')) || 0, ease: 'none',
      scrollTrigger: { trigger: '.hero', start: 'top top', end: 'bottom top', scrub: true } });
  });

  /* ---------- reveal once ---------- */
  var revealEls = gsap.utils.toArray('[data-reveal]');
  if (revealEls.length) {
    gsap.set(revealEls, { autoAlpha: 0, y: 28 });
    ScrollTrigger.batch(revealEls, {
      start: 'top 88%', once: true,
      onEnter: function (batch) { gsap.to(batch, { autoAlpha: 1, y: 0, duration: .8, stagger: .07, ease: 'power2.out', overwrite: true }); }
    });
  }

  /* ---------- counters ---------- */
  document.querySelectorAll('[data-count]').forEach(function (el) {
    var end = parseInt(el.getAttribute('data-count'), 10) || 0;
    el.textContent = '0';
    var obj = { v: 0 };
    gsap.to(obj, { v: end, duration: 1.4, ease: 'power2.out',
      scrollTrigger: { trigger: el, start: 'top 90%', once: true },
      onUpdate: function () { el.textContent = Math.round(obj.v); } });
  });

  /* ---------- release timeline progress ---------- */
  var prog = document.getElementById('tlProgress');
  if (prog) gsap.to(prog, { scaleX: 1, ease: 'none',
    scrollTrigger: { trigger: '.tl', start: 'top 75%', end: 'bottom 60%', scrub: .6 } });

  /* ---------- horizontal agents (desktop, pinned) ---------- */
  var mm = gsap.matchMedia();
  mm.add('(min-width: 901px)', function () {
    var track2 = document.getElementById('agentsTrack');
    var section = document.getElementById('agents');
    if (!track2 || !section) return;
    var vp = document.getElementById('agentsViewport');
    if (vp) vp.classList.add('pin-ok');
    var dist = function () { return Math.max(0, track2.scrollWidth - window.innerWidth + 56); };
    var tween = gsap.to(track2, { x: function () { return -dist(); }, ease: 'none',
      scrollTrigger: { trigger: section, start: 'top top', end: function () { return '+=' + dist(); },
        pin: true, scrub: 1, anticipatePin: 1, invalidateOnRefresh: true } });
    return function () { tween.scrollTrigger && tween.scrollTrigger.kill(); tween.kill(); gsap.set(track2, { x: 0 }); if (vp) vp.classList.remove('pin-ok'); };
  });

  /* ---------- phone tilt + cursor glow (fine pointer only) ---------- */
  if (window.matchMedia('(pointer: fine)').matches) {
    var stage = document.getElementById('stage'), phone = document.getElementById('heroPhone');
    if (stage && phone) {
      var rY = gsap.quickTo(phone, 'rotationY', { duration: .6, ease: 'power3' });
      var rX = gsap.quickTo(phone, 'rotationX', { duration: .6, ease: 'power3' });
      stage.addEventListener('pointermove', function (e) {
        var r = stage.getBoundingClientRect();
        rY(((e.clientX - r.left) / r.width - .5) * 16);
        rX(-((e.clientY - r.top) / r.height - .5) * 12);
      });
      stage.addEventListener('pointerleave', function () { rY(0); rX(0); });
    }
    var glow = document.getElementById('glow');
    if (glow) {
      var gX = gsap.quickTo(glow, 'left', { duration: .8, ease: 'power3' });
      var gY = gsap.quickTo(glow, 'top', { duration: .8, ease: 'power3' });
      window.addEventListener('pointermove', function (e) { gX(e.clientX); gY(e.clientY); });
    }
  }

  window.addEventListener('load', function () { ScrollTrigger.refresh(); });
})();
