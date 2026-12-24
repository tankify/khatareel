// Holds the state of the screen and connects the steps to the server.
//
// The server knows the truth. After every change, and while background jobs run, the page on screen is loaded again,
// so moving around during long work is always safe.
import { byId, call, createTasks, keyed, showStatus, updateRows } from './screen.js';
import { drawStories } from './stories.js';
import { drawEpisodes } from './episodes.js';
import { drawScreenplay } from './screenplay.js';
import { drawAssets } from './assets.js';
import { drawFrames } from './frames.js';
import { drawVoices } from './voices.js';
import { drawVideo } from './video.js';
import { createJobs } from './jobs.js';
import { watchActivity } from './activity.js';
import { drawAdmin, drawTrace, loadAdmin } from './admin.js';

const EXAMPLE = 'A boy, Yuvraj, is sitting on a bench in Shivaji Park in Mumbai. He looks around and finds '
  + 'Sachin Tendulkar practising. He goes to him and asks for cricket tips.';

/** All eval runs are about this same subject. */
const EVALS_SUBJECT = '00000000-0000-0000-0000-000000000000';

const state = {
  me: null, // the signed-in person
  view: 'stories',
  batch: null, // the idea on screen, with its stories
  recent: [], // earlier ideas
  episodes: [], // the outline of the picked story
  progress: [], // how far each episode is
  draft: null, // the episode being edited
  episode: null, // the episode on screen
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
const tasks = createTasks(render);
const jobs = createJobs(render, jobEnded => {
  if (STEPS_OF_STORY.includes(state.view) || (state.view === 'admin' && jobEnded)) load();
});

/** What each page needs from the server, besides the episodes. */
const PAGES = {
  stories: async () => ({ recent: await call('/api/stories/recent') }),
  episodes: async () => ({}),
  screenplay: async episode => ({ screenplay: await call(`/api/screenplay?episodeId=${episode.id}`) }),
  assets: async () => ({ assets: await call(`/api/assets?storyId=${pickedStory().id}`) }),
  frames: async episode => {
    const [screenplay, frames] = await Promise.all(
      [call(`/api/screenplay?episodeId=${episode.id}`), call(`/api/frames?episodeId=${episode.id}`)]);
    return { screenplay, frames };
  },
  voices: async episode => ({ voices: await call(`/api/voices?episodeId=${episode.id}`) }),
  video: async episode => ({ video: await call(`/api/video?episodeId=${episode.id}`) }),
  admin: async () => ({ admin: await loadAdmin() }),
  account: async () => ({}),
};
const STEPS_OF_STORY = ['episodes', 'screenplay', 'assets', 'frames', 'voices', 'video'];
const STEPS_OF_EPISODE = ['screenplay', 'frames', 'voices', 'video'];

const pickedStory = () => state.batch?.stories.find(story => story.id === state.batch.selectedStoryId);

function render() {
  const readOnly = state.me?.role === 'VIEWER';
  document.body.classList.toggle('read-only', readOnly);
  byId('write').disabled = tasks.has('stories');
  drawAccount();
  jobs.draw(readOnly);
  countLetters();
  drawSteps();
  for (const view of document.querySelectorAll('[data-view]')) {
    view.hidden = view.dataset.view !== state.view;
  }
  const busy = whatIsBusy();
  const shown = { ...state, story: pickedStory(), totals: addUp(state.progress) };
  drawStories(shown, busy, { pick, next: () => go('episodes'), open });
  drawEpisodes(shown, busy, {
    edit: episode => { state.draft = { ...episode }; render(); },
    cancel: () => { state.draft = null; render(); },
    save: saveDraft,
    film: episode => go('screenplay', episode),
  });
  drawScreenplay(shown, busy, {
    choose: chooseEpisode,
    edit: shot => { state.shotDraft = { ...shot }; render(); },
    cancel: () => { state.shotDraft = null; render(); },
    save: saveShot,
  });
  drawAssets(shown, busy, {
    draw: asset => change(`asset:${asset.id}`, `Drawing ${asset.name}.`, '/api/assets/draw', { assetId: asset.id }),
    lock: asset => change(`asset:${asset.id}`, 'Locking.', '/api/assets/lock', { assetId: asset.id }),
    edit: asset => { state.assetDraft = { ...asset }; render(); },
    cancel: () => { state.assetDraft = null; render(); },
    save: saveAsset,
  });
  drawFrames(shown, busy, {
    choose: chooseEpisode,
    draw: shot => change(`shot:${shot.id}`, `Drawing shot ${shot.number}.`, '/api/frames/draw',
      { episodeId: state.episode.id, shotId: shot.id }),
  });
  drawVoices(shown, busy, readOnly, {
    choose: chooseEpisode,
    record: line => change(`line:${line.shotId}`, `Recording shot ${line.shotNumber}.`, '/api/voices/record',
      { episodeId: state.episode.id, shotId: line.shotId }),
    changeVoice: (speaker, voiceId) => change('voice', 'Changing the voice.', '/api/voices/change',
      { episodeId: state.episode.id, speaker, voiceId }),
  });
  drawVideo(shown, busy, readOnly, { choose: chooseEpisode });
  drawAdmin(state.admin, { showTrace, changeRole });
  const evalsRun = tasks.has('start:EVALS') || jobs.working('EVALS', [EVALS_SUBJECT]);
  byId('quick-evals').disabled = evalsRun;
  byId('full-evals').disabled = evalsRun;
}

/** Answers which buttons must wait, because the same work is already going on. */
function whatIsBusy() {
  const everyone = [state.batch?.id, ...state.episodes.map(episode => episode.id)];
  return {
    task: scope => tasks.has(scope),
    /** Is a job doing this part for the episode on screen? */
    part: part => jobs.working(part, [state.batch?.id, state.episode?.id]),
    /** Is a job doing this part for any episode? */
    all: part => tasks.has(`start:${part}`) || jobs.working(part, everyone),
  };
}

function addUp(progress) {
  const sum = field => progress.reduce((total, episode) => total + episode[field], 0);
  return {
    withoutScreenplay: progress.filter(episode => !episode.shots).length,
    shotsToDraw: sum('shotsToDraw'),
    linesToRecord: sum('linesToRecord'),
    videosToMake: progress.filter(episode => !episode.videoReady).length,
  };
}

function drawAccount() {
  if (!state.me) return;
  byId('to-account').textContent = state.me.name;
  byId('to-admin').hidden = state.me.role !== 'ADMIN';
  byId('password-note').hidden = !state.me.startingPassword;
  byId('account-title').textContent = state.me.name;
  byId('account-role').textContent = {
    VIEWER: 'You can look at your stories, but not change them.',
    CREATOR: 'You can create stories and videos. Only you can see them.',
    ADMIN: 'You can create stories, manage people and see how the app is running. Only you can see your stories.',
  }[state.me.role];
}

function drawSteps() {
  const hasEpisodes = state.episodes.length > 0;
  const steps = [
    ['Stories', 'stories', true],
    ['Episodes', 'episodes', Boolean(pickedStory())],
    ['Screenplay', 'screenplay', hasEpisodes],
    ['Characters and places', 'assets', hasEpisodes],
    ['Pictures', 'frames', hasEpisodes],
    ['Voices', 'voices', hasEpisodes],
    ['Video', 'video', hasEpisodes],
  ];
  updateRows(byId('steps'), steps.map(([name, view, isOpen]) => {
    const button = document.createElement('button');
    button.type = 'button';
    button.textContent = name;
    button.disabled = !isOpen;
    if (view === state.view) button.setAttribute('aria-current', 'step');
    button.addEventListener('click', () => go(view));
    const item = document.createElement('li');
    item.append(button);
    return keyed(item, name, isOpen, view === state.view);
  }));
}

function countLetters() {
  byId('count').textContent = `${idea.value.length} / 500`;
}

/** Opens a page. This always works, whatever is being made at the moment. */
function go(view, episode = state.episode ?? state.episodes[0]) {
  state.view = view;
  state.draft = null;
  state.shotDraft = null;
  state.assetDraft = null;
  chooseEpisode(episode);
  scrollTo(0, 0);
}

function chooseEpisode(episode) {
  if (episode?.id !== state.episode?.id) forgetEpisode();
  state.episode = episode ?? null;
  state.shotDraft = null;
  tasks.report('');
  render();
  load();
}

let loading = null;

/** Loads the page on screen. An answer for a page that was left in the meantime is thrown away. */
async function load() {
  const page = () => [state.view, state.batch?.id, pickedStory()?.id, state.episode?.id].join();
  const wanted = page();
  if (loading?.page === wanted) {
    loading.again = true; // something changed while the last answer was on its way
    return;
  }
  const mine = { page: wanted, again: false };
  loading = mine;
  try {
    const { view } = state;
    const story = pickedStory();
    const [plan, progress] = story && STEPS_OF_STORY.includes(view)
      ? await Promise.all(
        [call(`/api/episodes?storyId=${story.id}`), call(`/api/productions/progress?storyId=${story.id}`)])
      : [{ episodes: state.episodes }, state.progress];
    const { episodes } = plan;
    const episode = episodes.find(each => each.id === state.episode?.id) ?? episodes[0] ?? null;
    const nothingToShow = STEPS_OF_EPISODE.includes(view) && !episode;
    const content = nothingToShow ? {} : await PAGES[view](episode);
    if (page() !== wanted) return;
    if (episode?.id !== state.episode?.id) forgetEpisode();
    Object.assign(state, { episodes, progress, episode }, content);
  } catch (error) {
    if (page() === wanted) tasks.report(error.message);
  } finally {
    if (loading === mine) loading = null;
  }
  render();
  if (mine.again) load();
}

/** Sends one change, then shows the new truth. Different changes can run side by side. */
function change(scope, text, path, body, whenDone = () => {}) {
  return tasks.run(scope, text, async () => {
    whenDone(await call(path, body));
    load();
  });
}

function startJob(step, body, path = '/api/productions/all') {
  return tasks.run(`start:${step}`, '', () => jobs.start(path, body));
}

const startForAll = step => startJob(step, { batchId: state.batch.id, step });
const startForEpisode = step => startJob(step, { episodeId: state.episode.id, step }, '/api/productions/episode');

function open(batch) {
  state.batch = batch;
  forgetEpisodes();
  idea.value = batch.idea;
  tasks.report('');
  render();
  byId('stories').scrollIntoView({ block: 'start' });
}

function pick(story) {
  const batchId = state.batch.id;
  change('pick', 'Saving your pick.', '/api/stories/select', { batchId, storyId: story.id }, batch => {
    if (state.batch?.id !== batchId) return;
    state.batch = batch;
    forgetEpisodes();
  });
}

function forgetEpisodes() {
  state.episodes = [];
  state.progress = [];
  state.episode = null;
  state.assets = [];
  forgetEpisode();
}

/** So that the content of one episode is never shown under the title of another. */
function forgetEpisode() {
  state.screenplay = null;
  state.frames = [];
  state.voices = null;
  state.video = null;
}

function saveDraft() {
  const { id, title, summary, cliffhanger } = state.draft;
  change('save', 'Saving.', '/api/episodes/edit',
    { storyId: pickedStory().id, episodeId: id, title, summary, cliffhanger },
    plan => {
      if (state.draft?.id !== id) return;
      state.draft = null;
      state.episodes = plan.episodes;
    });
}

function saveShot() {
  const { id, action, speaker, line, emotion, seconds } = state.shotDraft;
  change('save', 'Saving.', '/api/screenplay/edit-shot',
    { episodeId: state.episode.id, shotId: id, action, speaker, line, emotion, seconds },
    screenplay => {
      if (state.shotDraft?.id !== id) return;
      state.shotDraft = null;
      state.screenplay = screenplay;
    });
}

function saveAsset() {
  const { id, label, look } = state.assetDraft;
  change('save', 'Saving.', '/api/assets/edit', { assetId: id, label, look },
    changed => {
      if (state.assetDraft?.id !== id) return;
      state.assetDraft = null;
      state.assets = state.assets.map(asset => (asset.id === id ? changed : asset));
    });
}

function lockAll() {
  const drawn = state.assets.filter(asset => asset.picture && !asset.locked);
  tasks.run('lock', 'Locking.', async () => {
    for (const asset of drawn) {
      await call('/api/assets/lock', { assetId: asset.id });
    }
    load();
  });
}

function showTrace(traceId) {
  byId('trace-id').value = traceId;
  return tasks.run('trace', 'Loading.', async () => {
    drawTrace(await call(`/api/monitor/trace?id=${encodeURIComponent(traceId)}`));
    byId('trace-form').scrollIntoView({ block: 'center' });
  });
}

function changeRole(name, role) {
  change('users', 'Saving.', '/api/users/role', { name, role });
}

byId('idea-form').addEventListener('submit', event => {
  event.preventDefault();
  state.batch = null;
  forgetEpisodes();
  change('stories', 'Writing and scoring three stories. This can take a minute.', '/api/stories/create',
    { idea: idea.value }, batch => {
      if (!state.batch) state.batch = batch; // unless an earlier idea was opened while waiting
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
  change('episodes', 'Writing the episodes. This can take a minute.', '/api/episodes/write',
    { batchId: state.batch.id });
});
byId('make-series').addEventListener('click', () => {
  if (!confirm('This makes everything that is still missing in all episodes. It also locks looks that you have not '
    + 'locked yet. With pictures drawn on this computer it can take an hour. Start?')) return;
  startJob('VIDEOS', { batchId: state.batch.id }, '/api/productions/series');
});
byId('write-screenplay').addEventListener('click', () => {
  const isNew = !state.screenplay?.scenes.length;
  if (!isNew && !confirm('This replaces this screenplay, including your edits, and its pictures. Continue?')) return;
  state.shotDraft = null;
  startForEpisode(isNew ? 'SCREENPLAYS' : 'SCREENPLAYS_AGAIN');
});
byId('write-all-screenplays').addEventListener('click', () => {
  const someMissing = state.progress.some(episode => !episode.shots);
  if (!someMissing && !confirm('This replaces the screenplays of all episodes, including your edits, and their '
    + 'pictures. Continue?')) return;
  state.shotDraft = null;
  startForAll(someMissing ? 'SCREENPLAYS' : 'SCREENPLAYS_AGAIN');
});

byId('find-assets').addEventListener('click', () => {
  state.assetDraft = null;
  change('find', 'Reading all episodes and describing every character, place and prop.', '/api/assets/design',
    { storyId: pickedStory().id });
});
byId('draw-assets').addEventListener('click', () => startForAll('LOOKS'));
byId('lock-assets').addEventListener('click', lockAll);
byId('to-frames').addEventListener('click', () => go('frames'));
byId('draw-frames').addEventListener('click', () => startForEpisode('PICTURES'));
byId('draw-all-frames').addEventListener('click', () => startForAll('PICTURES'));
byId('record-voices').addEventListener('click', () => startForEpisode('VOICES'));
byId('record-all-voices').addEventListener('click', () => startForAll('VOICES'));
byId('make-video').addEventListener('click', () => startForEpisode('VIDEOS'));
byId('make-all-videos').addEventListener('click', () => startForAll('VIDEOS'));

byId('to-admin').addEventListener('click', () => go('admin'));
byId('refresh-admin').addEventListener('click', () => go('admin'));
byId('quick-evals').addEventListener('click', () => startJob('EVALS', { size: 'QUICK' }, '/api/evals/run'));
byId('full-evals').addEventListener('click', () => startJob('EVALS', { size: 'FULL' }, '/api/evals/run'));
byId('trace-form').addEventListener('submit', event => {
  event.preventDefault();
  showTrace(byId('trace-id').value.trim());
});
byId('user-form').addEventListener('submit', event => {
  event.preventDefault();
  const form = event.target;
  const path = event.submitter?.value === 'reset' ? '/api/users/password' : '/api/users/add';
  const { name, role, password } = form.elements;
  change('users', 'Saving.', path, { name: name.value, role: role.value, password: password.value },
    () => form.reset());
});
byId('to-account').addEventListener('click', () => go('account'));
byId('password-form').addEventListener('submit', event => {
  event.preventDefault();
  const form = event.target;
  tasks.run('save', 'Saving.', async () => {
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
  await call('/api/session/active', {}); // opening the page counts too
  watchActivity();
  await load();
  jobs.look();
}

render();
start().catch(error => showStatus(error.message, true));
