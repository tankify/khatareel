const EXAMPLE = 'A boy, Yuvraj, is sitting on a bench in Shivaji Park in Mumbai. He looks around and finds '
  + 'Sachin Tendulkar practising. He goes to him and asks for cricket tips.';
const STEPS = ['Stories', 'Episodes', 'Characters and places', 'Pictures', 'Voice', 'Video'];
const MARKS = [['Hook', 'hook'], ['Story arc', 'arc'], ['Fits the idea', 'ideaFit']];

const byId = id => document.getElementById(id);
const idea = byId('idea');
const status = byId('status');

let batch = null;
let recent = [];
let busy = false;

async function call(path, body) {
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

/** Runs one request at a time and shows what is happening. */
async function run(message, action) {
  if (busy) return;
  busy = true;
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
    busy = false;
    render();
  }
}

function showStatus(text, isError = false) {
  status.textContent = text;
  status.classList.toggle('error', isError);
}

function render() {
  byId('write').disabled = busy;
  byId('count').textContent = `${idea.value.length} / 500`;
  renderSteps();
  byId('stories').replaceChildren(...(batch ? batch.stories.map(storyCard) : []));
  byId('earlier').hidden = recent.length === 0;
  byId('recent').replaceChildren(...recent.map(recentRow));
}

async function loadRecent() {
  recent = await call('/api/stories/recent');
  render();
}

function recentRow(earlier) {
  const picked = earlier.stories.find(story => story.id === earlier.selectedStoryId);
  const text = document.createElement('span');
  text.textContent = earlier.idea;
  const state = document.createElement('span');
  state.textContent = picked ? `Picked: ${picked.title}` : 'Nothing picked yet';
  const button = document.createElement('button');
  button.type = 'button';
  button.disabled = busy;
  button.setAttribute('aria-current', String(earlier.id === batch?.id));
  button.append(text, state);
  button.addEventListener('click', () => {
    batch = earlier;
    idea.value = earlier.idea;
    showStatus('');
    render();
    byId('stories').scrollIntoView({ block: 'center' });
  });
  const row = document.createElement('li');
  row.append(button);
  return row;
}

function renderSteps() {
  byId('steps').replaceChildren(...STEPS.map((name, index) => {
    const item = document.createElement('li');
    const isStories = index === 0;
    const picked = Boolean(batch?.selectedStoryId);
    item.dataset.state = isStories ? (picked ? 'done' : 'now') : 'later';
    item.textContent = isStories ? (picked ? `${name}: picked` : name) : `${name} (coming)`;
    return item;
  }));
}

function storyCard(story) {
  const card = byId('story-template').content.cloneNode(true).firstElementChild;
  const picked = story.id === batch.selectedStoryId;
  const set = (selector, text) => { card.querySelector(selector).textContent = text; };
  set('h2', story.title);
  set('.average', story.average.toFixed(1));
  set('.logline', story.logline);
  set('.reason', `Judge: ${story.reason}`);
  set('.body', story.body);
  card.querySelector('.average').setAttribute('aria-label', `Score ${story.average.toFixed(1)} out of 10`);
  card.querySelector('.marks').append(...MARKS.flatMap(([label, field]) => markRow(label, story[field])));
  card.classList.toggle('picked', picked);

  const button = card.querySelector('.pick');
  button.textContent = picked ? 'Picked' : 'Pick this story';
  button.disabled = picked || busy;
  button.addEventListener('click', () => run('Saving your pick.', async () => {
    batch = await call('/api/stories/select', { batchId: batch.id, storyId: story.id });
    await loadRecent();
  }));
  return card;
}

function markRow(label, mark) {
  const name = document.createElement('dt');
  name.textContent = label;
  const bar = document.createElement('dd');
  bar.className = 'bar';
  const fill = document.createElement('span');
  fill.style.width = `${mark * 10}%`;
  bar.append(fill);
  const value = document.createElement('dd');
  value.textContent = mark;
  return [name, bar, value];
}

byId('idea-form').addEventListener('submit', event => {
  event.preventDefault();
  batch = null;
  run('Writing and scoring three stories. This can take a minute.', async () => {
    batch = await call('/api/stories/create', { idea: idea.value });
    await loadRecent();
  });
});
byId('example').addEventListener('click', () => {
  idea.value = EXAMPLE;
  render();
  idea.focus();
});
idea.addEventListener('input', () => { byId('count').textContent = `${idea.value.length} / 500`; });

render();
call('/api/info')
  .then(info => {
    byId('provider').textContent = `Model: ${info.provider}`;
    byId('sample-note').hidden = info.provider !== 'sample';
  })
  .then(loadRecent)
  .catch(error => showStatus(error.message, true));
