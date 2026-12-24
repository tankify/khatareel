// Step 2: the outline of the series.
import { byId, fromTemplate, keyed, showButton, updateRows } from './screen.js';

export function drawEpisodes({ story, episodes, draft }, busy, actions) {
  byId('picked-title').textContent = story?.title ?? '';
  byId('picked-logline').textContent = story?.logline ?? '';
  const writing = busy.task('episodes');
  showButton('write-episodes', true, writing, episodes.length ? 'Write a new outline' : 'Write episodes');
  byId('write-episodes').classList.toggle('quiet', episodes.length > 0);
  showButton('make-series', episodes.length > 0, writing || busy.all('VIDEOS'), 'Make all videos');
  updateRows(byId('episodes'), episodes.map(episode => {
    const last = episode.number === episodes.length;
    return draft?.id === episode.id
      ? editor(draft, last, actions)
      : episodeRow(episode, last, actions);
  }));
}

function episodeRow(episode, last, { edit, film }) {
  const row = fromTemplate('episode-template', {
    '.number': episode.number,
    h3: episode.title,
    '.summary': episode.summary,
    '.ending': last ? 'The story ends here.' : `Ends on: ${episode.cliffhanger}`,
  });
  const filmButton = row.querySelector('.film');
  filmButton.addEventListener('click', () => film(episode));
  const button = row.querySelector('.edit');
  button.setAttribute('aria-label', `Edit episode ${episode.number}`);
  button.addEventListener('click', () => edit(episode));
  return keyed(row, episode, last);
}

/** Typed text goes straight into the draft, so it survives a failed save. */
function editor(draft, last, { save, cancel }) {
  const row = fromTemplate('editor-template', { '.number': draft.number });
  row.querySelector('.cliffhanger-field').hidden = last;
  for (const field of ['title', 'summary', 'cliffhanger']) {
    const input = row.querySelector(`[name="${field}"]`);
    input.value = draft[field];
    input.required = field !== 'cliffhanger' || !last;
    input.addEventListener('input', () => { draft[field] = input.value; });
  }
  row.querySelector('.cancel').addEventListener('click', cancel);
  row.querySelector('form').addEventListener('submit', event => {
    event.preventDefault();
    save();
  });
  return keyed(row, 'editor', draft.id);
}
