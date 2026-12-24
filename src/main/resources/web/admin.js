// The admin page: health, alerts, traces, speed, quality and people.
import { byId, call } from './screen.js';

const ROLES = ['VIEWER', 'CREATOR', 'ADMIN'];
const seconds = milliseconds => `${(milliseconds / 1000).toFixed(milliseconds < 10000 ? 2 : 0)} s`;
const time = text => new Date(text).toLocaleString([], { dateStyle: 'medium', timeStyle: 'short' });

export async function loadAdmin() {
  const [monitor, evals, users] = await Promise.all(
    ['/api/monitor', '/api/evals', '/api/users'].map(path => call(path)));
  return { ...monitor, evals, users };
}

export function drawAdmin(admin, { showTrace, changeRole }) {
  if (!admin) return;
  const problems = admin.checks.filter(check => !check.healthy);
  byId('admin-state').textContent = problems.length
    ? `${problems.length} of ${admin.checks.length} checks need attention.`
    : 'Everything works.';

  fill('checks', ['Part', 'State', 'Details'], admin.checks.map(check => (
    [check.name, check.healthy ? 'Works' : 'Problem', check.details])));
  fill('alerts', ['When', 'What', 'Details', 'Trace'], admin.alerts.map(alert => (
    [time(alert.createdAt), alert.subject, alert.message, traceButton(alert.traceId, showTrace)])),
  'No alerts so far.');
  fill('problems', ['When', 'What went wrong', 'Trace'], admin.problems.map(line => (
    [time(line.loggedAt), line.message, traceButton(line.traceId, showTrace)])),
  'No problems so far.');
  fill('work', ['Work', 'Times', 'Failed', 'Typical', 'Slow'], admin.work.map(work => (
    [work.name, work.count, work.failures, seconds(work.typicalMilliseconds), seconds(work.slowMilliseconds)])),
  'Nothing measured yet.');
  fill('evals', ['When', 'Check', 'Passed', 'Stories, of 10', 'Listening, of 5', 'Since the last one', 'What fails'],
    admin.evals.map(run => [
      time(run.createdAt), `${run.size === 'QUICK' ? 'Quick' : 'Full'}, ${run.model}`,
      `${run.passed} of ${run.total}${run.skipped ? `, ${run.skipped} skipped` : ''}`,
      run.storyScore ?? 'None', run.listeningScore ?? 'None',
      run.changes ? list(run.changes, 'No change') : 'First of its kind',
      list(run.failed.map(check => (check.details ? `${check.name} (${check.details})` : check.name)), 'Nothing'),
    ]), 'Not checked yet. Click “Quick check of the agents”.');
  fill('users', ['Name', 'Role', 'Password'], admin.users.map(user => (
    [user.name, rolePicker(user, changeRole), user.startingPassword ? 'Still the starting one' : 'Changed'])));
}

/** Shows the timed steps and the log lines of one trace. */
export function drawTrace({ steps, lines }) {
  fill('spans', ['Started', 'Step', 'Took', 'Problem'], steps.map(span => (
    [new Date(span.startedAt).toLocaleTimeString(), span.name, seconds(span.milliseconds), span.error || 'None'])),
  'No timed steps for this trace ID.');
  fill('trace-lines', ['Time', 'Level', 'Log line'], lines.map(line => (
    [new Date(line.loggedAt).toLocaleTimeString(), line.level, logText(line)])),
  'No log lines for this trace ID. They are kept for 14 days.');
}

function logText(line) {
  if (!line.error) return line.message;
  const details = document.createElement('details');
  const summary = document.createElement('summary');
  summary.textContent = line.message;
  const stack = document.createElement('pre');
  stack.textContent = line.error;
  details.append(summary, stack);
  return details;
}

function traceButton(traceId, showTrace) {
  const button = document.createElement('button');
  button.type = 'button';
  button.className = 'link';
  button.textContent = traceId;
  button.addEventListener('click', () => showTrace(traceId));
  return button;
}

function rolePicker(user, changeRole) {
  const select = document.createElement('select');
  select.setAttribute('aria-label', `Role of ${user.name}`);
  select.append(...ROLES.map(role => new Option(role[0] + role.slice(1).toLowerCase(), role)));
  select.value = user.role;
  select.addEventListener('change', () => changeRole(user.name, select.value));
  return select;
}

/** One line for each item. A long list can be folded out. */
function list(items, emptyText) {
  if (!items.length) return emptyText;
  const lines = document.createElement('ul');
  lines.append(...items.map(text => {
    const line = document.createElement('li');
    line.textContent = text;
    return line;
  }));
  if (items.length <= 3) return lines;
  const details = document.createElement('details');
  const summary = document.createElement('summary');
  summary.textContent = `${items.length} things`;
  details.append(summary, lines);
  return details;
}

/** Cells are text or elements, never HTML, so nothing a person typed can run. */
function fill(id, titles, rows, emptyText) {
  const table = byId(id);
  if (!rows.length) {
    table.replaceChildren(row('td', [emptyText]));
    return;
  }
  table.replaceChildren(row('th', titles), ...rows.map(cells => row('td', cells)));
}

function row(type, cells) {
  const line = document.createElement('tr');
  line.append(...cells.map(content => {
    const cell = document.createElement(type);
    cell.append(content);
    return cell;
  }));
  return line;
}
