// Step 6: one fixed voice per character, and every line spoken.
import { byId, clock, episodeTabs, fromTemplate } from './screen.js';

/** Lines without a recording, or with one that no longer fits the words or the voice. */
export const linesToRecord = voices => (voices?.lines ?? []).filter(line => !line.recording?.current);

export function drawVoices({ episodes, episode, voices, busy, looping, readOnly }, actions) {
  const lines = voices?.lines ?? [];
  const waiting = linesToRecord(voices).length;
  byId('voice-title').textContent = episode ? `${episode.number}. ${episode.title}` : '';
  byId('voice-count').textContent = lines.length
    ? `${lines.length - waiting} of ${lines.length} lines recorded`
    : 'Nobody speaks in this episode yet.';
  byId('voice-tabs').replaceChildren(...episodeTabs(episodes, episode, busy, actions.choose));
  const all = byId('record-voices');
  all.hidden = waiting === 0 || readOnly;
  all.disabled = busy;
  all.textContent = `Record ${waiting} ${waiting === 1 ? 'line' : 'lines'}`;
  byId('stop-voices').hidden = !looping;

  byId('roles').replaceChildren(...(voices?.roles ?? []).map(role => (
    rolePicker(role, voices.voices, busy || readOnly, actions.changeVoice))));
  keepPlaying(byId('lines'), lines.map(line => lineRow(line, busy, readOnly, actions.record)));
}

/** Redrawing while a line plays would cut it off, so rows that did not change stay in place. */
function keepPlaying(list, rows) {
  const old = new Map([...list.children].map(row => [row.dataset.key, row]));
  list.replaceChildren(...rows.map(row => old.get(row.dataset.key) ?? row));
}

function rolePicker(role, voices, disabled, changeVoice) {
  const picker = fromTemplate('role-template', { span: role.speaker });
  const select = picker.querySelector('select');
  select.append(...voices.map(voice => new Option(voice.description, voice.id)));
  select.value = role.voiceId;
  select.disabled = disabled;
  select.addEventListener('change', () => changeVoice(role.speaker, select.value));
  return picker;
}

function lineRow(line, busy, readOnly, record) {
  const { recording } = line;
  const row = fromTemplate('line-template', {
    '.seconds': `${line.shotNumber}`,
    '.line': `${line.speaker}: “${line.text}”`,
    '.details': recording ? clock(recording.milliseconds) : 'Not recorded yet',
  });
  row.dataset.key = JSON.stringify([line, busy, readOnly]);
  row.querySelector('.note').hidden = !recording || recording.current;
  const player = row.querySelector('audio');
  player.hidden = !recording;
  if (recording) player.src = `/api/sounds?name=${encodeURIComponent(recording.audio)}`;
  const button = row.querySelector('button');
  button.textContent = recording?.current ? 'Record again' : 'Record';
  button.hidden = readOnly || Boolean(recording?.current);
  button.disabled = busy;
  button.addEventListener('click', () => record(line));
  return row;
}
