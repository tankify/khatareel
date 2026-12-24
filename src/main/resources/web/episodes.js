// Step 2: the outline of the series.
import { byId, fromTemplate } from './screen.js';

export function drawEpisodes({ story, episodes, draft, busy }, actions) {
  byId('picked-title').textContent = story?.title ?? '';
  byId('picked-logline').textContent = story?.logline ?? '';
  const write = byId('write-episodes');
  write.textContent = episodes.length ? 'Write a new outline' : 'Write episodes';
  write.classList.toggle('quiet', episodes.length > 0);
  write.disabled = busy;
  byId('episodes').replaceChildren(...episodes.map(episode => {
    const last = episode.number === episodes.length;
    return draft?.id === episode.id
      ? editor(draft, last, busy, actions)
      : episodeRow(episode, last, busy, actions);
  }));
}

function episodeRow(episode, last, busy, { edit, film }) {
  const row = fromTemplate('episode-template', {
    '.number': episode.number,
    h3: episode.title,
    '.summary': episode.summary,
    '.ending': last ? 'The story ends here.' : `Ends on: ${episode.cliffhanger}`,
  });
  const filmButton = row.querySelector('.film');
  filmButton.disabled = busy;
  filmButton.addEventListener('click', () => film(episode));
  const button = row.querySelector('.edit');
  button.disabled = busy;
  button.setAttribute('aria-label', `Edit episode ${episode.number}`);
  button.addEventListener('click', () => edit(episode));
  return row;
}

/** Typed text goes straight into the draft, so it survives a failed save. */
function editor(draft, last, busy, { save, cancel }) {
  const row = fromTemplate('editor-template', { '.number': draft.number });
  row.querySelector('.cliffhanger-field').hidden = last;
  for (const field of ['title', 'summary', 'cliffhanger']) {
    const input = row.querySelector(`[name="${field}"]`);
    input.value = draft[field];
    input.required = field !== 'cliffhanger' || !last;
    input.addEventListener('input', () => { draft[field] = input.value; });
  }
  row.querySelector('[type="submit"]').disabled = busy;
  row.querySelector('.cancel').disabled = busy;
  row.querySelector('.cancel').addEventListener('click', cancel);
  row.querySelector('form').addEventListener('submit', event => {
    event.preventDefault();
    save();
  });
  return row;
}
