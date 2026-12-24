// Shared helpers for every part of the screen.

export const byId = id => document.getElementById(id);

/** Copies a <template> and fills it: { selector: text }. */
export function fromTemplate(templateId, texts) {
  const element = byId(templateId).content.cloneNode(true).firstElementChild;
  for (const [selector, text] of Object.entries(texts)) {
    element.querySelector(selector).textContent = text;
  }
  return element;
}

export async function call(path, body) {
  const options = body && {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  };
  let response;
  try {
    response = await fetch(path, options);
  } catch {
    throw new Error('KathaReel is not running. Start it again in the terminal.');
  }
  const reply = await response.json();
  if (!response.ok) {
    throw new Error(`${reply.message} (trace ${reply.traceId})`);
  }
  return reply;
}

export function showStatus(text, isError = false) {
  byId('status').textContent = text;
  byId('status').classList.toggle('error', isError);
}

/** Runs one request at a time, with a running clock, and redraws before and after. */
export function createRunner(render) {
  const runner = {
    busy: false,
    async run(message, action) {
      if (runner.busy) return;
      runner.busy = true;
      const started = Date.now();
      const tick = () => showStatus(`${message} ${Math.round((Date.now() - started) / 1000)} s`);
      tick();
      const timer = setInterval(tick, 1000);
      render();
      try {
        await action();
        showStatus('');
      } catch (error) {
        showStatus(error.message, true);
      } finally {
        clearInterval(timer);
        runner.busy = false;
        render();
      }
    },
  };
  return runner;
}
