// Signing in, and creating an account, with the same two fields.
import { byId, call, showStatus } from './screen.js';

const MODES = {
  signIn: { path: '/api/session/sign-in', button: 'Sign in', other: 'Create an account', minLength: 0, autocomplete: 'current-password' },
  signUp: { path: '/api/session/sign-up', button: 'Create account', other: 'I have an account', minLength: 8, autocomplete: 'new-password' },
};

const form = byId('sign-in-form');
const { name, password } = form.elements;
const submit = form.querySelector('[type="submit"]');
let mode = MODES.signIn;

function change(newMode) {
  mode = newMode;
  submit.textContent = mode.button;
  byId('switch').textContent = mode.other;
  byId('rules').hidden = mode !== MODES.signUp;
  password.minLength = mode.minLength;
  password.autocomplete = mode.autocomplete;
  showStatus('');
  name.focus();
}

if (location.search === '?ended') {
  showStatus('Please sign in again. You are signed out after 1 hour without activity, and when KathaReel restarts.');
}

byId('switch').addEventListener('click', () => change(mode === MODES.signIn ? MODES.signUp : MODES.signIn));

form.addEventListener('submit', async event => {
  event.preventDefault();
  submit.disabled = true;
  showStatus('One moment.');
  try {
    await call(mode.path, { name: name.value, password: password.value });
    location.assign('/');
  } catch (error) {
    showStatus(error.message, true);
    submit.disabled = false;
  }
});
