// Background jobs: shows what is running and tells the screen when something changed.
import { byId, call, fromTemplate, keyed, updateRows } from './screen.js';

const EVERY_MILLISECONDS = 2000;
const isActive = job => job.status === 'WAITING' || job.status === 'RUNNING';

/** Which parts of the work each kind of job touches. */
const EVERYTHING = ['SCREENPLAYS', 'LOOKS', 'PICTURES', 'VOICES', 'VIDEOS'];
const PARTS = {
  SCREENPLAYS: ['SCREENPLAYS'],
  SCREENPLAYS_AGAIN: ['SCREENPLAYS'],
  LOOKS: ['LOOKS'],
  PICTURES: ['PICTURES'],
  VOICES: ['VOICES'],
  VIDEOS: ['PICTURES', 'VOICES', 'VIDEOS'],
  EVALS_QUICK: ['EVALS'],
  EVALS_FULL: ['EVALS'],
};
const partsOf = job => (job.kind === 'SERIES' ? EVERYTHING : PARTS[job.kind.replace(/^(ALL|EPISODE)_/, '')] ?? []);

/**
 * @param onChange   the list of running jobs changed, so buttons may change
 * @param onProgress a job did a step, so there may be something new to show; told whether a job ended
 */
export function createJobs(onChange, onProgress) {
  let active = [];
  let failed = null;
  let timer = null;

  function draw(readOnly) {
    updateRows(byId('jobs'), [
      ...active.map(job => card(job.title, job.step || 'Waiting for its turn',
        readOnly ? null : ['Cancel', () => cancel(job)])),
      ...(failed ? [card(`${failed.title}: stopped`, `${failed.error} (trace ${failed.traceId})`,
        ['Close', () => { failed = null; onChange(); }], true)] : []),
    ]);
  }

  async function look() {
    clearTimeout(timer);
    try {
      update(await call('/api/jobs'));
    } catch {
      // The server may be restarting. The next look finds out.
    }
    clearTimeout(timer);
    timer = setTimeout(look, EVERY_MILLISECONDS);
  }

  function update(jobs) {
    const before = active;
    active = jobs.filter(isActive);
    const finished = before.filter(old => !active.some(job => job.id === old.id));
    failed = jobs.find(job => job.status === 'FAILED' && finished.some(old => old.id === job.id)) ?? failed;
    if (JSON.stringify(before) !== JSON.stringify(active)) {
      onChange();
      onProgress(finished.length > 0);
    }
  }

  async function cancel(job) {
    try {
      update(await call('/api/jobs/cancel', { jobId: job.id }));
    } catch {
      await look(); // it finished just before the click
    }
  }

  return {
    look,
    draw,
    /** Is a job doing this part of the work for one of these subjects? */
    working: (part, subjectIds) => active.some(job => subjectIds.includes(job.subjectId) && partsOf(job).includes(part)),
    async start(path, body) {
      failed = null;
      await call(path, body);
      await look();
    },
  };
}

function card(title, text, button, isError = false) {
  const element = fromTemplate('job-template', { strong: title, p: text });
  element.classList.toggle('error', isError);
  const control = element.querySelector('button');
  control.hidden = !button;
  if (button) {
    control.textContent = button[0];
    control.addEventListener('click', button[1]);
  }
  return keyed(element, title, text, button?.[0], isError);
}
