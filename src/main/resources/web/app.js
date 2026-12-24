// Holds the state of the screen and connects the steps to the server.
import { byId, call, createRunner, showStatus } from './screen.js';
import { drawStories } from './stories.js';
import { drawEpisodes } from './episodes.js';
import { drawScreenplay } from './screenplay.js';
import { drawAssets } from './assets.js';
import { drawFrames, shotsToDraw } from './frames.js';
import { drawVoices, linesToRecord } from './voices.js';
import { drawVideo } from './video.js';
import { createJobs } from './jobs.js';
import { drawAdmin, drawSpans, loadAdmin } from './admin.js';

const EXAMPLE = 'A boy, Yuvraj, is sitting on a bench in Shivaji Park in Mumbai. He looks around and finds '
  + 'Sachin Tendulkar practising. He goes to him and asks for cricket tips.';

const state = {
  me: null, // the signed-in person
  view: 'stories',
  batch: null, // the idea on screen, with its stories
  recent: [], // earlier ideas
  episodes: [], // the outline of the picked story
  draft: null, // the episode being edited
  episode: null, // the episode whose screenplay is on screen
  screenplay: null,
  shotDraft: null, // the shot being edited
  assets: [], // characters, places and props of the picked story
  assetDraft: null, // the asset being edited
  frames: [], // the pictures of the episode on screen
  voices: null, // the speakers and lines of the episode on screen
  video: null, // the video of the episode on screen
  admin: null, // what the admin page shows
};
const idea = byId('idea');
const runner = createRunner(render);
const jobs = createJobs(render, reloadView);

const pickedStory = () => state.batch?.stories.find(story => story.id === state.batch.selectedStoryId);

function render() {
  const { busy, looping } = runner;
  const readOnly = state.me?.role === 'VIEWER';
  document.body.classList.toggle('read-only', readOnly);
  byId('write').disabled = busy;
  drawAccount();
  jobs.draw(readOnly);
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
  drawAssets({ ...state, busy, looping }, {
    draw: asset => runner.run(`Drawing ${asset.name}.`, () => drawAsset(asset)),
    lock: asset => runner.run('Locking.', () => lockAsset(asset)),
    edit: asset => { state.assetDraft = { ...asset }; render(); },
    cancel: () => { state.assetDraft = null; render(); },
    save: saveAsset,
  });
  drawFrames({ ...state, busy, looping }, {
    choose: showFrames,
    draw: shot => runner.run(`Drawing shot ${shot.number}.`, () => drawFrame(shot)),
  });
  const series = byId('make-series');
  series.hidden = !state.episodes.length;
  series.disabled = busy || Boolean(jobs.of(state.batch?.id));
  drawVoices({ ...state, busy, looping, readOnly }, {
    choose: showVoices,
    record: line => runner.run(`Recording shot ${line.shotNumber}.`, () => recordLine(line)),
    changeVoice: (speaker, voiceId) => runner.run('Changing the voice.', async () => {
      state.voices = await call('/api/voices/change', { episodeId: state.episode.id, speaker, voiceId });
    }),
  });
  const job = jobs.of(state.episode?.id) ?? jobs.of(state.batch?.id);
  drawVideo({ ...state, job, busy, readOnly }, { choose: showVideo });
  drawAdmin(state.admin, { showTrace, changeRole });
}

function drawAccount() {
  if (!state.me) return;
  byId('to-account').textContent = state.me.name;
  byId('to-admin').hidden = state.me.role !== 'ADMIN';
  byId('password-note').hidden = !state.me.startingPassword;
  byId('account-title').textContent = state.me.name;
  byId('account-role').textContent = {
    VIEWER: 'You can look at everything.',
    CREATOR: 'You can create and change everything about the stories.',
    ADMIN: 'You can create everything, manage people and see how the app is running.',
  }[state.me.role];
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
    { name: 'Characters and places', view: 'assets', open: state.episodes.length > 0, action: showAssets },
    {
      name: 'Pictures',
      view: 'frames',
      open: state.episodes.length > 0,
      action: () => showFrames(state.episode ?? state.episodes[0]),
    },
    {
      name: 'Voices',
      view: 'voices',
      open: state.episodes.length > 0,
      action: () => showVoices(state.episode ?? state.episodes[0]),
    },
    {
      name: 'Video',
      view: 'video',
      open: state.episodes.length > 0,
      action: () => showVideo(state.episode ?? state.episodes[0]),
    },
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
  state.assetDraft = null;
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
  state.assets = [];
  state.frames = [];
  state.voices = null;
  state.video = null;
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

function showAssets() {
  show('assets');
  runner.run('Loading.', async () => {
    state.assets = await call(`/api/assets?storyId=${pickedStory().id}`);
  });
}

function replaceAsset(changed) {
  state.assets = state.assets.map(asset => (asset.id === changed.id ? changed : asset));
}

async function drawAsset(asset) {
  replaceAsset(await call('/api/assets/draw', { assetId: asset.id }));
}

async function lockAsset(asset) {
  replaceAsset(await call('/api/assets/lock', { assetId: asset.id }));
}

function saveAsset() {
  const { id, label, look } = state.assetDraft;
  runner.run('Saving.', async () => {
    replaceAsset(await call('/api/assets/edit', { assetId: id, label, look }));
    state.assetDraft = null;
  });
}

function showFrames(episode) {
  state.episode = episode;
  state.screenplay = null;
  state.frames = [];
  show('frames');
  runner.run('Loading.', async () => {
    state.screenplay = await call(`/api/screenplay?episodeId=${episode.id}`);
    state.frames = await call(`/api/frames?episodeId=${episode.id}`);
  });
}

async function drawFrame(shot) {
  const frame = await call('/api/frames/draw', { episodeId: state.episode.id, shotId: shot.id });
  state.frames = [...state.frames.filter(old => old.shotId !== shot.id), frame];
}

function showVoices(episode) {
  state.episode = episode;
  state.voices = null;
  show('voices');
  runner.run('Loading.', loadVoices);
}

async function loadVoices() {
  state.voices = await call(`/api/voices?episodeId=${state.episode.id}`);
}

async function recordLine(line) {
  const recording = await call('/api/voices/record', { episodeId: state.episode.id, shotId: line.shotId });
  state.voices = {
    ...state.voices,
    lines: state.voices.lines.map(old => (old.shotId === line.shotId ? { ...old, recording } : old)),
  };
}

function showVideo(episode) {
  state.episode = episode;
  state.video = null;
  show('video');
  runner.run('Loading.', loadVideo);
}

async function loadVideo() {
  state.video = await call(`/api/video?episodeId=${state.episode.id}`);
}

function showAdmin() {
  show('admin');
  runner.run('Loading.', async () => { state.admin = await loadAdmin(); });
}

async function showTrace(traceId) {
  byId('trace-id').value = traceId;
  await runner.run('Loading.', async () => {
    drawSpans(await call(`/api/monitor/trace?id=${encodeURIComponent(traceId)}`));
  });
  byId('trace-form').scrollIntoView({ block: 'center' });
}

function changeRole(name, role) {
  runner.run('Saving.', async () => {
    const users = await call('/api/users/role', { name, role });
    state.admin = { ...state.admin, users };
  });
}

/** A finished job may have changed what is on screen. */
function reloadView() {
  const load = { voices: loadVoices, video: loadVideo, admin: async () => { state.admin = await loadAdmin(); } };
  if (load[state.view]) runner.run('Loading.', load[state.view]);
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
  runner.run('Writing scenes and shots. This can take a minute.', async () => {
    state.screenplay = await call('/api/screenplay/write', { episodeId: state.episode.id });
  });
});

byId('find-assets').addEventListener('click', () => {
  state.assetDraft = null;
  runner.run('Reading all episodes and describing every character, place and prop.', async () => {
    state.assets = await call('/api/assets/design', { storyId: pickedStory().id });
  });
});
byId('draw-assets').addEventListener('click', () => runner.runEach(
  state.assets.filter(asset => !asset.picture), asset => `Drawing ${asset.name}`, drawAsset));
byId('lock-assets').addEventListener('click', () => runner.runEach(
  state.assets.filter(asset => asset.picture && !asset.locked), asset => `Locking ${asset.name}`, lockAsset));
byId('draw-frames').addEventListener('click', () => runner.runEach(
  shotsToDraw(state.screenplay, state.frames), shot => `Drawing shot ${shot.number}`, drawFrame));
byId('to-frames').addEventListener('click', () => showFrames(state.episode ?? state.episodes[0]));
byId('stop-assets').addEventListener('click', runner.stop);
byId('stop-frames').addEventListener('click', runner.stop);

byId('record-voices').addEventListener('click', () => runner.runEach(
  linesToRecord(state.voices), line => `Recording ${line.speaker} in shot ${line.shotNumber}`, recordLine));
byId('stop-voices').addEventListener('click', runner.stop);
byId('make-video').addEventListener('click', () => runner.run('Starting.', () => (
  jobs.start('/api/productions/episode', { episodeId: state.episode.id }))));
byId('make-series').addEventListener('click', () => {
  if (!confirm('This makes everything that is still missing in all episodes. It also locks looks that you have not '
    + 'locked yet. With pictures drawn on this computer it can take an hour. Start?')) return;
  runner.run('Starting.', () => jobs.start('/api/productions/series', { batchId: state.batch.id }));
});
byId('to-admin').addEventListener('click', showAdmin);
byId('refresh-admin').addEventListener('click', showAdmin);
byId('run-evals').addEventListener('click', () => runner.run('Starting.', () => jobs.start('/api/evals/run', {})));
byId('trace-form').addEventListener('submit', event => {
  event.preventDefault();
  showTrace(byId('trace-id').value.trim());
});
byId('user-form').addEventListener('submit', event => {
  event.preventDefault();
  const form = event.target;
  runner.run('Adding.', async () => {
    const users = await call('/api/users/add',
      { name: form.elements.name.value, role: form.elements.role.value, password: form.elements.password.value });
    state.admin = { ...state.admin, users };
    form.reset();
  });
});
byId('to-account').addEventListener('click', () => show('account'));
byId('password-form').addEventListener('submit', event => {
  event.preventDefault();
  const form = event.target;
  runner.run('Saving.', async () => {
    await call('/api/session/password',
      { oldPassword: form.oldPassword.value, newPassword: form.newPassword.value });
    location.assign('/sign-in'); // a new password ends every session
  });
});
byId('sign-out').addEventListener('click', async () => {
  await call('/api/session/sign-out', {});
  location.assign('/sign-in');
});

async function start() {
  state.me = await call('/api/session');
  const info = await call('/api/info');
  byId('provider').textContent = `${info.provider}, pictures ${info.imageProvider}, voices ${info.voiceProvider}`;
  byId('sample-note').hidden = info.provider !== 'sample';
  await loadRecent();
  jobs.look();
}

render();
start().catch(error => showStatus(error.message, true));
