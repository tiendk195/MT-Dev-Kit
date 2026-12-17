// Motion layer for the MT Dev Kit site: marquee, copy-hash, GSAP 3.15.1 entrance
// and reveals, ScrollTrigger scrubs, Lenis 1.3.30 smooth scroll.
// Everything here is optional: with prefers-reduced-motion or without GSAP the
// page stays static and fully readable.

(function () {
  'use strict';

  var reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  var releaseHash = 'cc1fc5b53d21413b6ae8592c0d07cd217b40d35e3c6422c68af24350bef7ae27';

  // ---- seamless marquee: the track is its own duplicate ----
  var track = document.getElementById('mqTrack');
  if (track) track.innerHTML = track.innerHTML + track.innerHTML;

  // ---- copy the full release hash ----
  var copyButton = document.getElementById('copyHash');
  var hashNode = document.getElementById('hashCode');
  if (copyButton && hashNode) {
    var resetLabel = copyButton.textContent;
    copyButton.addEventListener('click', function () {
      var value = hashNode.getAttribute('title') || releaseHash;
      var done = function () {
        copyButton.textContent = 'Đã sao chép ✓';
        window.setTimeout(function () { copyButton.textContent = resetLabel; }, 1800);
      };
      var byHand = function () {
        var area = document.createElement('textarea');
        area.value = value;
        area.setAttribute('readonly', '');
        area.style.position = 'fixed';
        area.style.top = '-1000px';
        document.body.appendChild(area);
        area.select();
        try {
          document.execCommand('copy');
          done();
        } catch (error) {
          copyButton.textContent = 'Chọn mã rồi sao chép';
        }
        document.body.removeChild(area);
      };
      if (navigator.clipboard && window.isSecureContext) navigator.clipboard.writeText(value).then(done, byHand);
      else byHand();
    });
  }

  if (reduced || !window.gsap) return;

  var gsap = window.gsap;
  var ScrollTrigger = window.ScrollTrigger;
  if (ScrollTrigger) gsap.registerPlugin(ScrollTrigger);
  gsap.ticker.lagSmoothing(0);

  // ---- smooth scroll ----
  var lenis = null;
  if (window.Lenis) {
    lenis = new window.Lenis({ lerp: 0.1, autoRaf: false, smoothWheel: true });
    if (ScrollTrigger) lenis.on('scroll', ScrollTrigger.update);
    gsap.ticker.add(function (time) { lenis.raf(time * 1000); });
  }

  document.querySelectorAll('a[href^="#"]').forEach(function (link) {
    link.addEventListener('click', function (event) {
      var id = link.getAttribute('href');
      if (!id || id === '#') return;
      var target = document.querySelector(id);
      if (!target) return;
      event.preventDefault();
      if (lenis) lenis.scrollTo(target, { offset: -84, duration: 1.15 });
      else window.scrollTo({ top: target.getBoundingClientRect().top + window.scrollY - 84, behavior: 'smooth' });
    });
  });

  // ---- hero entrance (runs once, on load) ----
  if (document.querySelector('.hero')) {
    var intro = gsap.timeline({ defaults: { ease: 'power3.out', duration: 0.9 }, delay: 0.12 });
    intro
      .fromTo('.hero .pill', { opacity: 0, y: 14 }, { opacity: 1, y: 0, duration: 0.6 })
      .fromTo('.hero .h-line > span', { yPercent: 112 }, { yPercent: 0, duration: 1.05, stagger: 0.12 }, 0.08)
      .fromTo('.hero .stage', { opacity: 0 }, { opacity: 1, duration: 1.1, ease: 'power2.out' }, 0.18)
      .fromTo('.hero .lead', { opacity: 0, y: 18 }, { opacity: 1, y: 0, duration: 0.7 }, 0.36)
      .fromTo('.hero .hero-cta .btn', { opacity: 0, y: 16 }, { opacity: 1, y: 0, duration: 0.6, stagger: 0.08 }, 0.46)
      .fromTo('.hero .hero-facts span', { opacity: 0, y: 10 }, { opacity: 1, y: 0, duration: 0.5, stagger: 0.06 }, 0.56)
      .fromTo('[data-chip]', { opacity: 0, scale: 0.92 }, { opacity: 1, scale: 1, ease: 'back.out(1.6)', duration: 0.7, stagger: 0.12 }, 0.72);

    gsap.to('[data-chip]', {
      y: -9, duration: 2.6, ease: 'sine.inOut', repeat: -1, yoyo: true, stagger: 0.4, delay: 1.8
    });
  }

  if (!ScrollTrigger) return;

  // ---- slow drifting orbs behind the hero ----
  gsap.utils.toArray('[data-parallax]').forEach(function (orb) {
    var amount = parseFloat(orb.getAttribute('data-parallax')) || 10;
    gsap.to(orb, {
      yPercent: amount,
      ease: 'none',
      scrollTrigger: { trigger: '.hero', start: 'top top', end: 'bottom top', scrub: true }
    });
  });

  // ---- section reveals ----
  var reveals = gsap.utils.toArray('[data-reveal]');
  if (reveals.length) {
    gsap.set(reveals, { autoAlpha: 0, y: 26 });
    ScrollTrigger.batch(reveals, {
      start: 'top 88%',
      once: true,
      onEnter: function (batch) {
        gsap.to(batch, { autoAlpha: 1, y: 0, duration: 0.7, stagger: 0.08, ease: 'power2.out', overwrite: true });
      }
    });
  }

  // ---- counters ----
  gsap.utils.toArray('[data-count]').forEach(function (node) {
    var target = parseFloat(node.getAttribute('data-count')) || 0;
    var state = { value: 0 };
    gsap.to(state, {
      value: target,
      duration: 1.4,
      ease: 'power2.out',
      scrollTrigger: { trigger: node, start: 'top 90%', once: true },
      onUpdate: function () { node.textContent = Math.round(state.value); }
    });
  });

  // ---- release timeline fills as the section scrolls ----
  var progress = document.getElementById('tlProgress');
  if (progress) {
    gsap.fromTo(progress, { scaleX: 0 }, {
      scaleX: 1,
      ease: 'none',
      transformOrigin: 'left center',
      scrollTrigger: { trigger: '.tl', start: 'top 78%', end: 'bottom 58%', scrub: true }
    });
  }

  // ---- pointer glow on desktop ----
  if (window.matchMedia('(pointer: fine)').matches) {
    var glow = document.getElementById('glow');
    if (glow) {
      var moveX = gsap.quickTo(glow, 'left', { duration: 0.6, ease: 'power3' });
      var moveY = gsap.quickTo(glow, 'top', { duration: 0.6, ease: 'power3' });
      window.addEventListener('pointermove', function (event) {
        moveX(event.clientX);
        moveY(event.clientY);
      });
    }
  }

  // The 3D scenes change the page height; re-measure when they report in.
  document.addEventListener('mt:layout', function () { ScrollTrigger.refresh(); });
  window.addEventListener('load', function () { ScrollTrigger.refresh(); });
})();
