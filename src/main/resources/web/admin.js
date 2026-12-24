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
  fill('work', ['Work', 'Times', 'Failed', 'Typical', 'Slow'], admin.work.map(work => (
    [work.name, work.count, work.failures, seconds(work.typicalMilliseconds), seconds(work.slowMilliseconds)])),
  'Nothing measured yet.');
  fill('evals', ['When', 'Model', 'Passed', 'What failed'], admin.evals.map(run => (
    [time(run.createdAt), run.model, `${run.passed} of ${run.total}`,
      run.checks.filter(check => !check.passed).map(check => (
        check.details ? `${check.name} (${check.details})` : check.name)).join('; ') || 'Nothing'])),
  'Not checked yet. Click “Check the agents”.');
  fill('users', ['Name', 'Role', 'Password'], admin.users.map(user => (
    [user.name, rolePicker(user, changeRole), user.startingPassword ? 'Still the starting one' : 'Changed'])));
}

export function drawSpans(spans) {
  fill('spans', ['Started', 'Step', 'Took', 'Problem'], spans.map(span => (
    [new Date(span.startedAt).toLocaleTimeString(), span.name, seconds(span.milliseconds), span.error || 'None'])),
  'Nothing is saved for this trace ID.');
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
