// Holds the state of the screen and connects the steps to the server.
import { byId, call, createRunner, showStatus } from './screen.js';
import { drawStories } from './stories.js';
import { drawEpisodes } from './episodes.js';
import { drawScreenplay } from './screenplay.js';

const EXAMPLE = 'A boy, Yuvraj, is sitting on a bench in Shivaji Park in Mumbai. He looks around and finds '
  + 'Sachin Tendulkar practising. He goes to him and asks for cricket tips.';
const LATER_STEPS = ['Characters and places', 'Pictures', 'Voice', 'Video'];

const state = {
  view: 'stories',
  batch: null, // the idea on screen, with its stories
  recent: [], // earlier ideas
  episodes: [], // the outline of the picked story
  draft: null, // the episode being edited
  episode: null, // the episode whose screenplay is on screen
  screenplay: null,
  shotDraft: null, // the shot being edited
};
const idea = byId('idea');
const runner = createRunner(render);

const pickedStory = () => state.batch?.stories.find(story => story.id === state.batch.selectedStoryId);

function render() {
  const { busy } = runner;
  byId('write').disabled = busy;
  countLetters();
  drawSteps();
  for (const view of document.querySelectorAll('[data-view]')) {
    view.hidden = view.dataset.view !== state.view;
  }
  drawStories({ ...state, busy }, { pick, next: showEpisodes, open });
  drawEpisodes({ ...state, story: pickedStory(), busy }, {
    edit: episode => { state.draft = { ...episode }; render(); },
    cancel: () => { state.draft = null; render(); },
    save: saveDraft,
    film: showScreenplay,
  });
  drawScreenplay({ ...state, busy }, {
    choose: showScreenplay,
    edit: shot => { state.shotDraft = { ...shot }; render(); },
    cancel: () => { state.shotDraft = null; render(); },
    save: saveShot,
  });
}

function drawSteps() {
  const steps = [
    { name: 'Stories', view: 'stories', open: true, action: () => show('stories') },
    { name: 'Episodes', view: 'episodes', open: Boolean(pickedStory()), action: showEpisodes },
    {
      name: 'Screenplay',
      view: 'screenplay',
      open: state.episodes.length > 0,
      action: () => showScreenplay(state.episode ?? state.episodes[0]),
    },
    ...LATER_STEPS.map(name => ({ name: `${name} (coming)`, open: false })),
  ];
  byId('steps').replaceChildren(...steps.map(step => {
    const button = document.createElement('button');
    button.type = 'button';
    button.textContent = step.name;
    button.disabled = !step.open || runner.busy;
    if (step.view === state.view) button.setAttribute('aria-current', 'step');
    button.addEventListener('click', step.action);
    const item = document.createElement('li');
    item.append(button);
    return item;
  }));
}

function countLetters() {
  byId('count').textContent = `${idea.value.length} / 500`;
}

function show(view) {
  state.view = view;
  state.draft = null;
  state.shotDraft = null;
  showStatus('');
  render();
  scrollTo(0, 0);
}

function open(batch) {
  state.batch = batch;
  forgetEpisodes();
  idea.value = batch.idea;
  showStatus('');
  render();
  byId('stories').scrollIntoView({ block: 'start' });
}

async function loadRecent() {
  state.recent = await call('/api/stories/recent');
  render();
}

function pick(story) {
  runner.run('Saving your pick.', async () => {
    state.batch = await call('/api/stories/select', { batchId: state.batch.id, storyId: story.id });
    forgetEpisodes();
    await loadRecent();
  });
}

function forgetEpisodes() {
  state.episodes = [];
  state.episode = null;
  state.screenplay = null;
}

function showEpisodes() {
  forgetEpisodes();
  show('episodes');
  runner.run('Loading.', async () => {
    const plan = await call(`/api/episodes?storyId=${pickedStory().id}`);
    state.episodes = plan.episodes;
  });
}

function saveDraft() {
  const { id, title, summary, cliffhanger } = state.draft;
  runner.run('Saving.', async () => {
    const plan = await call('/api/episodes/edit',
      { storyId: pickedStory().id, episodeId: id, title, summary, cliffhanger });
    state.episodes = plan.episodes;
    state.draft = null;
  });
}

function showScreenplay(episode) {
  state.episode = episode;
  state.screenplay = null;
  show('screenplay');
  runner.run('Loading.', async () => {
    state.screenplay = await call(`/api/screenplay?episodeId=${episode.id}`);
  });
}

function saveShot() {
  const { id, action, speaker, line, emotion, seconds } = state.shotDraft;
  runner.run('Saving.', async () => {
    state.screenplay = await call('/api/screenplay/edit-shot',
      { episodeId: state.episode.id, shotId: id, action, speaker, line, emotion, seconds });
    state.shotDraft = null;
  });
}

byId('idea-form').addEventListener('submit', event => {
  event.preventDefault();
  state.batch = null;
  forgetEpisodes();
  runner.run('Writing and scoring three stories. This can take a minute.', async () => {
    state.batch = await call('/api/stories/create', { idea: idea.value });
    await loadRecent();
  });
});
byId('example').addEventListener('click', () => {
  idea.value = EXAMPLE;
  countLetters();
  idea.focus();
});
idea.addEventListener('input', countLetters);
byId('write-episodes').addEventListener('click', () => {
  if (state.episodes.length && !confirm('This replaces the outline, your edits and the screenplays. Continue?')) return;
  state.draft = null;
  runner.run('Writing the episodes. This can take a minute.', async () => {
    const plan = await call('/api/episodes/write', { batchId: state.batch.id });
    forgetEpisodes();
    state.episodes = plan.episodes;
  });
});
byId('write-screenplay').addEventListener('click', () => {
  if (state.screenplay?.scenes.length && !confirm('This replaces this screenplay, including your edits. Continue?')) return;
  state.shotDraft = null;
  runner.run('Writing scenes and shots. This can take a minute or two.', async () => {
    state.screenplay = await call('/api/screenplay/write', { episodeId: state.episode.id });
  });
});

render();
call('/api/info')
  .then(info => {
    byId('provider').textContent = `Model: ${info.provider}`;
    byId('sample-note').hidden = info.provider !== 'sample';
  })
  .then(loadRecent)
  .catch(error => showStatus(error.message, true));
