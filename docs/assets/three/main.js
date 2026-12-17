// Entry point for the 3D layer. Both scenes degrade to the CSS fallback when WebGL
// is missing or the import map cannot load; nothing here is required for the page
// to read or work.

import { initHero } from './hero.js';
import { initTour } from './tour.js';
import { repaintScreens } from './kit.js';

function boot() {
  let changed = false;

  const stage = document.getElementById('stage');
  if (stage) {
    try {
      if (initHero(stage)) changed = true;
    } catch (error) {
      console.warn('[mt-dev-kit] hero scene unavailable', error);
    }
  }

  const sticky = document.getElementById('tourSticky');
  if (sticky) {
    try {
      if (initTour(sticky)) changed = true;
    } catch (error) {
      console.warn('[mt-dev-kit] tour scene unavailable', error);
    }
  }

  // The screens are painted before the web fonts land; repaint once Inter and
  // JetBrains Mono are ready so the 3D mock matches the live app frame.
  if (document.fonts && document.fonts.ready) {
    document.fonts.ready.then(repaintScreens).catch(() => {});
  }

  // The scenes change the page height (tour section, hero canvas), so the motion
  // layer is told to re-measure its scroll triggers.
  if (changed) document.dispatchEvent(new CustomEvent('mt:layout'));
}

if (document.readyState === 'loading') {
  document.addEventListener('DOMContentLoaded', boot);
} else {
  boot();
}
