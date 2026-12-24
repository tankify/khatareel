// Step 1: compare the stories and pick one.
import { byId, fromTemplate, keyed, updateRows } from './screen.js';

const MARKS = [['Hook', 'hook'], ['Story arc', 'arc'], ['Fits the idea', 'ideaFit']];

export function drawStories({ batch, recent }, busy, { pick, next, open }) {
  const picking = busy.task('pick');
  updateRows(byId('stories'), (batch?.stories ?? []).map(story => storyCard(story, batch, picking, pick, next)));
  byId('earlier').hidden = recent.length === 0;
  updateRows(byId('recent'), recent.map(earlier => recentRow(earlier, batch, open)));
}

function storyCard(story, batch, busy, pick, next) {
  const picked = story.id === batch.selectedStoryId;
  const score = story.average.toFixed(1);
  const card = fromTemplate('story-template', {
    h2: story.title,
    '.average': score,
    '.logline': story.logline,
    '.reason': `Judge: ${story.reason}`,
    '.body': story.body,
    '.pick': picked ? 'Picked. Continue to episodes' : 'Pick this story',
  });
  card.classList.toggle('picked', picked);
  card.querySelector('.average').setAttribute('aria-label', `Score ${score} out of 10`);
  card.querySelector('.marks').append(...MARKS.flatMap(([label, field]) => markRow(label, story[field])));
  const button = card.querySelector('.pick');
  button.disabled = busy;
  button.classList.toggle('quiet', !picked && Boolean(batch.selectedStoryId));
  button.addEventListener('click', () => (picked ? next() : pick(story)));
  return keyed(card, story, batch.selectedStoryId, busy);
}

function markRow(label, mark) {
  const name = document.createElement('dt');
  name.textContent = label;
  const bar = document.createElement('dd');
  bar.className = 'bar';
  const fill = document.createElement('span');
  fill.style.width = `${mark * 10}%`;
  bar.append(fill);
  const value = document.createElement('dd');
  value.textContent = mark;
  return [name, bar, value];
}

function recentRow(earlier, batch, open) {
  const picked = earlier.stories.find(story => story.id === earlier.selectedStoryId);
  const row = fromTemplate('recent-template', {
    '.idea': earlier.idea,
    '.state': picked ? `Picked: ${picked.title}` : 'Nothing picked yet',
  });
  const button = row.querySelector('button');
  button.setAttribute('aria-current', String(earlier.id === batch?.id));
  button.addEventListener('click', () => open(earlier));
  return keyed(row, earlier, earlier.id === batch?.id);
}
