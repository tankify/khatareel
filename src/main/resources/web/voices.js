// Step 6: one fixed voice per character, and every line spoken.
import { byId, clock, count, fromTemplate, keyed, showButton, showEpisodeTabs, updateRows } from './screen.js';

export function drawVoices({ episodes, episode, voices, totals }, busy, readOnly, actions) {
  const lines = voices?.lines ?? [];
  const waiting = lines.filter(line => !line.recording?.current).length;
  byId('voice-title').textContent = episode ? `${episode.number}. ${episode.title}` : '';
  byId('voice-count').textContent = lines.length
    ? `${lines.length - waiting} of ${lines.length} lines recorded`
    : voices ? 'Nobody speaks in this episode yet.' : 'Loading.';
  showEpisodeTabs(byId('voice-tabs'), episodes, episode, actions.choose);
  const working = busy.part('VOICES');
  showButton('record-voices', waiting > 0 && !readOnly, working, `Record ${count(waiting, 'line')}`);
  showButton('record-all-voices', Boolean(voices) && totals.linesToRecord > waiting && !readOnly, busy.all('VOICES'),
    `Record all episodes, ${count(totals.linesToRecord, 'line')}`);

  updateRows(byId('roles'), (voices?.roles ?? []).map(role => (
    rolePicker(role, voices.voices, readOnly || busy.task('voice'), actions.changeVoice))));
  updateRows(byId('lines'), lines.map(line => (
    lineRow(line, working || busy.task(`line:${line.shotId}`), readOnly, actions.record))));
}

function rolePicker(role, voices, disabled, changeVoice) {
  const picker = fromTemplate('role-template', { span: role.speaker });
  const select = picker.querySelector('select');
  select.append(...voices.map(voice => new Option(voice.description, voice.id)));
  select.value = role.voiceId;
  select.disabled = disabled;
  select.addEventListener('change', () => changeVoice(role.speaker, select.value));
  return keyed(picker, role, disabled);
}

function lineRow(line, busy, readOnly, record) {
  const { recording } = line;
  const row = fromTemplate('line-template', {
    '.seconds': `${line.shotNumber}`,
    '.line': `${line.speaker}: “${line.text}”`,
    '.details': recording ? clock(recording.milliseconds) : 'Not recorded yet',
  });
  row.querySelector('.note').hidden = !recording || recording.current;
  const player = row.querySelector('audio');
  player.hidden = !recording;
  if (recording) player.src = `/api/sounds?name=${encodeURIComponent(recording.audio)}`;
  const button = row.querySelector('button');
  button.textContent = recording?.current ? 'Record again' : 'Record';
  button.hidden = readOnly || Boolean(recording?.current);
  button.disabled = busy;
  button.addEventListener('click', () => record(line));
  return keyed(row, line, busy, readOnly);
}
