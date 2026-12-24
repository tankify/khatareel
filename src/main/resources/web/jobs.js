// Background jobs: shows what is running and tells the screen when something finished.
import { byId, call, fromTemplate } from './screen.js';

const EVERY_MILLISECONDS = 2000;
const isActive = job => job.status === 'WAITING' || job.status === 'RUNNING';

export function createJobs(onChange, onFinished) {
  let active = [];
  let failed = null;
  let timer = null;

  function draw(readOnly) {
    byId('jobs').replaceChildren(
      ...active.map(job => card(job.title, job.step || 'Waiting for its turn', readOnly ? null : ['Cancel', () => cancel(job)])),
      ...(failed ? [card(`${failed.title} stopped`, `${failed.error} (trace ${failed.traceId})`,
        ['Close', () => { failed = null; onChange(); }], true)] : []),
    );
  }

  async function look() {
    clearTimeout(timer);
    try {
      update(await call('/api/jobs'));
    } catch {
      // The server may be restarting. The next look finds out.
    }
    timer = setTimeout(look, EVERY_MILLISECONDS);
  }

  function update(jobs) {
    const before = active;
    active = jobs.filter(isActive);
    const finished = before.filter(old => !active.some(job => job.id === old.id));
    failed = jobs.find(job => job.status === 'FAILED' && finished.some(old => old.id === job.id)) ?? failed;
    const changed = JSON.stringify(before) !== JSON.stringify(active);
    if (changed) onChange();
    if (finished.length) onFinished();
  }

  async function cancel(job) {
    update(await call('/api/jobs/cancel', { jobId: job.id }));
  }

  return {
    look,
    draw,
    of: subjectId => active.find(job => job.subjectId === subjectId),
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
  return element;
}
