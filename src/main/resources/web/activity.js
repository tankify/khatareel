// Tells the server that somebody is really here, so that the session goes on. Loading the page again on its own, as
// it does while jobs run, does not count.
import { call } from './screen.js';

const SIGNS = ['pointerdown', 'keydown', 'wheel', 'touchmove'];
const TELL_EVERY_MILLISECONDS = 20_000;

export function watchActivity() {
  let lastTold = Date.now(); // signing in has just started the time
  const active = () => {
    if (Date.now() - lastTold < TELL_EVERY_MILLISECONDS) return;
    lastTold = Date.now();
    call('/api/session/active', {}).catch(() => { lastTold = 0; }); // try again at the next sign
  };
  SIGNS.forEach(sign => addEventListener(sign, active, { passive: true, capture: true }));
}
