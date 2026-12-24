// Step 3: the scenes and shots of one episode.
import { byId, count, fromTemplate, keyed, showButton, showEpisodeTabs, updateRows } from './screen.js';

const TARGET_SECONDS = 60;
const TEXT_FIELDS = ['action', 'speaker', 'line', 'emotion'];

export function drawScreenplay({ episodes, episode, screenplay, shotDraft, totals }, busy, actions) {
  byId('film-title').textContent = episode ? `${episode.number}. ${episode.title}` : '';
  byId('film-ending').textContent = episode?.cliffhanger ? `Ends on: ${episode.cliffhanger}` : 'The story ends here.';
  showEpisodeTabs(byId('episode-tabs'), episodes, episode, actions.choose);

  const scenes = screenplay?.scenes ?? [];
  const missing = totals.withoutScreenplay;
  const writingThis = busy.part('SCREENPLAYS') || busy.task(`screenplay:${episode?.id}`);
  showButton('write-screenplay', Boolean(screenplay), writingThis, scenes.length ? 'Write it again' : 'Write screenplay');
  byId('write-screenplay').classList.toggle('quiet', scenes.length > 0);
  showButton('write-all-screenplays', episodes.length > 1, busy.all('SCREENPLAYS'), missing
    ? `Write ${count(missing, 'missing screenplay')}` : `Write all ${episodes.length} again`);
  byId('write-all-screenplays').classList.toggle('quiet', !missing);
  byId('length').textContent = scenes.length ? `${screenplay.totalSeconds} s of about ${TARGET_SECONDS} s` : '';

  const list = byId('scenes');
  updateRows(list, scenes.map(scene => {
    const time = scene.timeOfDay ? `, ${scene.timeOfDay.toLowerCase()}` : '';
    return keyed(fromTemplate('scene-template', { h2: `Scene ${scene.number}: ${scene.place}${time}` }), scene.id);
  }));
  scenes.forEach((scene, index) => {
    updateRows(list.children[index].querySelector('ol'), scene.shots.map(shot => (
      shotDraft?.id === shot.id ? shotEditor(shotDraft, actions) : shotRow(shot, actions))));
  });
}

function shotRow(shot, { edit }) {
  const row = fromTemplate('shot-template', {
    '.seconds': `${shot.seconds} s`,
    '.action': shot.action,
    '.line': shot.line ? `${shot.speaker}: “${shot.line}”` : '',
    '.details': [shot.emotion, shot.characters.join(', ')].filter(Boolean).join(' · '),
  });
  row.querySelector('.line').hidden = !shot.line;
  const button = row.querySelector('button');
  button.setAttribute('aria-label', `Edit shot ${shot.number}`);
  button.addEventListener('click', () => edit(shot));
  return keyed(row, shot);
}

/** Typed text goes straight into the draft, so it survives a failed save. */
function shotEditor(draft, { save, cancel }) {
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
  row.querySelector('.cancel').addEventListener('click', cancel);
  row.querySelector('form').addEventListener('submit', event => {
    event.preventDefault();
    save();
  });
  return keyed(row, 'editor', draft.id);
}
