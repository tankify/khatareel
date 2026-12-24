import { byId, call, showStatus } from './screen.js';

const form = byId('sign-in-form');

form.addEventListener('submit', async event => {
  event.preventDefault();
  const button = form.querySelector('button');
  button.disabled = true;
  showStatus('Signing in.');
  try {
    await call('/api/session/sign-in', { name: form.name.value, password: form.password.value });
    location.assign('/');
  } catch (error) {
    showStatus(error.message, true);
    button.disabled = false;
  }
});
