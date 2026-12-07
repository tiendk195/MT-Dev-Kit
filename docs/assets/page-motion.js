/* MT Dev Kit — lớp chuyển động trang (GSAP ScrollTrigger + Lenis).
   Nguyên tắc: tôn trọng prefers-reduced-motion; mọi phần tử chỉ "tối" trong lúc JS chuẩn bị,
   có cờ bảo hiểm js-anim bị gỡ sau 2.5s nếu thư viện không tải được; nội dung không bao giờ
   mất vĩnh viễn. Reveal một lần duy nhất, không lặp khi cuộn ngược. */
(function () {
  "use strict";
  var root = document.documentElement;
  var reduced = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  if (reduced || !window.gsap) return;

  var guard = setTimeout(function () { root.classList.remove("js-anim"); }, 2500);

  gsap.registerPlugin(ScrollTrigger);
  if (window.Lenis) {
    var lenis = new Lenis({ lerp: 0.12, wheelMultiplier: 1 });
    lenis.on("scroll", ScrollTrigger.update);
    gsap.ticker.add(function (t) { lenis.raf(t * 1000); });
    gsap.ticker.lagSmoothing(0);
    // neo điều hướng cuộn mượt thay vì nhảy cứng
    document.addEventListener("click", function (e) {
      var a = e.target.closest && e.target.closest('a[href^="#"]');
      if (!a) return;
      var id = a.getAttribute("href");
      if (!id || id === "#") return;
      var el = document.querySelector(id);
      if (!el) return;
      e.preventDefault();
      lenis.scrollTo(el, { offset: -72, duration: 1.1 });
    });
  }

  function reveal(targets, vars) {
    if (!targets.length) return;
    gsap.set(targets, { autoAlpha: 0, y: 18 });
    ScrollTrigger.batch(targets, {
      start: "top 88%",
      once: true,
      onEnter: function (batch) {
        gsap.to(batch, { autoAlpha: 1, y: 0, duration: 0.7, ease: "power2.out",
          stagger: 0.06, overwrite: true });
      }
    });
  }

  // section heads + thẻ: hiện một lần khi vào màn; bỏ section có moment (iris tự quản)
  var notMoment = function (el) { return !el.closest("[data-moment]"); };
  reveal([].slice.call(document.querySelectorAll(".section-head")).filter(notMoment), {});
  reveal([].slice.call(document.querySelectorAll(".card")).filter(notMoment), {});
  reveal([].slice.call(document.querySelectorAll(".stats .stat")), { });

  // cửa sổ hero: trôi nhẹ khi đứng yên + parallax khi cuộn
  var win = document.querySelector(".hero__window");
  if (win) {
    gsap.to(win, { y: -7, duration: 3.6, ease: "sine.inOut", yoyo: true, repeat: -1 });
    gsap.fromTo(win, { yPercent: 0 }, {
      yPercent: -6, ease: "none",
      scrollTrigger: { trigger: win, start: "top top", end: "bottom top", scrub: 0.6 }
    });
  }

  clearTimeout(guard);
  root.classList.add("js-anim-done");
})();
