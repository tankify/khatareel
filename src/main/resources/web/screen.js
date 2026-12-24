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

/** Fills a card that has an <img> and a .no-picture text. */
export function showPicture(card, name, description) {
  const image = card.querySelector('img');
  image.hidden = !name;
  card.querySelector('.no-picture').hidden = Boolean(name);
  if (name) {
    image.src = `/api/pictures?name=${encodeURIComponent(name)}`;
    image.alt = description;
  }
}

/** Seconds as people write them: 1:05. */
export function clock(milliseconds) {
  const seconds = Math.round(milliseconds / 1000);
  return `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}`;
}

export function episodeTabs(episodes, current, busy, choose) {
  return episodes.map(episode => {
    const button = document.createElement('button');
    button.type = 'button';
    button.className = 'quiet';
    button.textContent = `Episode ${episode.number}`;
    button.disabled = busy;
    if (episode.id === current?.id) button.setAttribute('aria-current', 'true');
    button.addEventListener('click', () => choose(episode));
    return button;
  });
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
  if (response.status === 401 && location.pathname !== '/sign-in') {
    location.assign('/sign-in');
    throw new Error('Sign in first.');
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
    looping: false,
    stopped: false,
    stop() {
      runner.stopped = true;
    },
    /** Does the same work for each item. Finished items stay finished when it is stopped or one fails. */
    async runEach(items, describe, work) {
      if (runner.busy) return;
      runner.looping = true;
      runner.stopped = false;
      await runner.run('', async say => {
        for (const [index, item] of items.entries()) {
          if (runner.stopped) break;
          say(`${describe(item)}, ${index + 1} of ${items.length}.`);
          await work(item);
          render();
        }
      });
    },
    async run(message, action) {
      if (runner.busy) return;
      runner.busy = true;
      let text = message;
      let started = Date.now();
      const tick = () => {
        const seconds = Math.round((Date.now() - started) / 1000);
        showStatus(`${text} ${seconds} s${runner.stopped ? '. Stopping after this one.' : ''}`);
      };
      const say = newText => {
        text = newText;
        started = Date.now();
        tick();
      };
      tick();
      const timer = setInterval(tick, 1000);
      render();
      try {
        await action(say);
        showStatus('');
      } catch (error) {
        showStatus(error.message, true);
      } finally {
        clearInterval(timer);
        runner.busy = false;
        runner.looping = false;
        runner.stopped = false;
        render();
      }
    },
  };
  return runner;
}
