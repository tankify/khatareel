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

export function showEpisodeTabs(list, episodes, current, choose) {
  updateRows(list, episodes.map(episode => {
    const button = document.createElement('button');
    button.type = 'button';
    button.className = 'quiet';
    button.textContent = `Episode ${episode.number}`;
    if (episode.id === current?.id) button.setAttribute('aria-current', 'true');
    button.addEventListener('click', () => choose(episode));
    return keyed(button, episode, episode.id === current?.id);
  }));
}

/** Shows a button only when it has something to do. */
export function showButton(id, visible, disabled, text) {
  const button = byId(id);
  button.hidden = !visible;
  button.disabled = disabled;
  button.textContent = text;
}

export const count = (number, one, many = `${one}s`) => `${number} ${number === 1 ? one : many}`;

let wasSignedIn = false;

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
    location.assign(wasSignedIn ? '/sign-in?ended' : '/sign-in');
    throw new Error('Sign in first.');
  }
  const reply = await response.json();
  if (!response.ok) {
    throw new Error(`${reply.message} (trace ${reply.traceId})`);
  }
  wasSignedIn = true;
  return reply;
}

export function showStatus(text, isError = false) {
  byId('status').textContent = text;
  byId('status').classList.toggle('error', isError);
}

/**
 * Shows new rows in a list, but leaves rows that did not change in place. So a playing voice goes on, and typing or
 * clicking is never interrupted by a redraw. Rows are compared by the key that keyed() gave them.
 */
export function updateRows(list, rows) {
  rows.forEach((row, index) => {
    const old = list.children[index];
    if (!old) list.append(row);
    else if (old.dataset.key !== row.dataset.key) old.replaceWith(row);
  });
  while (list.children.length > rows.length) list.lastElementChild.remove();
}

/** Marks a row with everything it was drawn from. */
export function keyed(row, ...parts) {
  row.dataset.key = JSON.stringify(parts);
  return row;
}

/**
 * Runs requests that take a while. Each has a scope, such as "shot:7": the same scope runs only once at a time, but
 * different ones run side by side, and nothing else on the screen is locked.
 */
export function createTasks(render) {
  const active = new Map();
  let problem = '';
  let timer = null;

  function tell() {
    const seconds = task => Math.round((Date.now() - task.started) / 1000);
    const running = [...active.values()].filter(task => task.text).map(task => `${task.text} ${seconds(task)} s`);
    showStatus([...running, problem].filter(Boolean).join('\n'), Boolean(problem));
  }

  function changed() {
    clearInterval(timer);
    timer = active.size ? setInterval(tell, 1000) : null;
    tell();
    render();
  }

  return {
    has: scope => active.has(scope),
    report(message) {
      problem = message;
      tell();
    },
    async run(scope, text, action) {
      if (active.has(scope)) return;
      active.set(scope, { text, started: Date.now() });
      problem = '';
      changed();
      try {
        await action();
      } catch (error) {
        problem = error.message;
      } finally {
        active.delete(scope);
        changed();
      }
    },
  };
}
