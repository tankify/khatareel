// Step 3: the scenes and shots of one episode.
import { byId, fromTemplate } from './screen.js';

const TARGET_SECONDS = 60;
const TEXT_FIELDS = ['action', 'speaker', 'line', 'emotion'];

export function drawScreenplay({ episodes, episode, screenplay, shotDraft, busy }, actions) {
  byId('film-title').textContent = episode ? `${episode.number}. ${episode.title}` : '';
  byId('film-ending').textContent = episode?.cliffhanger ? `Ends on: ${episode.cliffhanger}` : 'The story ends here.';
  byId('episode-tabs').replaceChildren(...episodes.map(each => episodeTab(each, episode, busy, actions)));

  const scenes = screenplay?.scenes ?? [];
  const write = byId('write-screenplay');
  write.textContent = scenes.length ? 'Write it again' : 'Write screenplay';
  write.classList.toggle('quiet', scenes.length > 0);
  write.disabled = busy;
  byId('length').textContent = scenes.length ? `${screenplay.totalSeconds} s of about ${TARGET_SECONDS} s` : '';
  byId('scenes').replaceChildren(...scenes.map(scene => sceneBlock(scene, shotDraft, busy, actions)));
}

function episodeTab(each, episode, busy, { choose }) {
  const button = document.createElement('button');
  button.type = 'button';
  button.className = 'quiet';
  button.textContent = `Episode ${each.number}`;
  button.disabled = busy;
  if (each.id === episode?.id) button.setAttribute('aria-current', 'true');
  button.addEventListener('click', () => choose(each));
  return button;
}

function sceneBlock(scene, draft, busy, actions) {
  const time = scene.timeOfDay ? `, ${scene.timeOfDay.toLowerCase()}` : '';
  const block = fromTemplate('scene-template', { h2: `Scene ${scene.number}: ${scene.place}${time}` });
  block.querySelector('ol').append(...scene.shots.map(shot => (
    draft?.id === shot.id ? shotEditor(draft, busy, actions) : shotRow(shot, busy, actions))));
  return block;
}

function shotRow(shot, busy, { edit }) {
  const row = fromTemplate('shot-template', {
    '.seconds': `${shot.seconds} s`,
    '.action': shot.action,
    '.line': shot.line ? `${shot.speaker}: “${shot.line}”` : '',
    '.details': [shot.emotion, shot.characters.join(', ')].filter(Boolean).join(' · '),
  });
  row.querySelector('.line').hidden = !shot.line;
  const button = row.querySelector('button');
  button.disabled = busy;
  button.setAttribute('aria-label', `Edit shot ${shot.number}`);
  button.addEventListener('click', () => edit(shot));
  return row;
}

/** Typed text goes straight into the draft, so it survives a failed save. */
function shotEditor(draft, busy, { save, cancel }) {
  const row = fromTemplate('shot-editor-template', {});
  const speaker = row.querySelector('[name="speaker"]');
  speaker.append(new Option('Nobody', ''), ...[...draft.characters, 'Narrator'].map(name => new Option(name, name)));
  for (const field of TEXT_FIELDS) {
    const input = row.querySelector(`[name="${field}"]`);
    input.value = draft[field];
    input.addEventListener('input', () => { draft[field] = input.value; });
  }
  const seconds = row.querySelector('[name="seconds"]');
  seconds.value = draft.seconds;
  seconds.addEventListener('input', () => { draft.seconds = Number(seconds.value); });
  row.querySelector('[type="submit"]').disabled = busy;
  row.querySelector('.cancel').disabled = busy;
  row.querySelector('.cancel').addEventListener('click', cancel);
  row.querySelector('form').addEventListener('submit', event => {
    event.preventDefault();
    save();
  });
  return row;
}
