// Step 1: compare the stories and pick one.
import { byId, fromTemplate } from './screen.js';

const MARKS = [['Hook', 'hook'], ['Story arc', 'arc'], ['Fits the idea', 'ideaFit']];

export function drawStories({ batch, recent, busy }, { pick, next, open }) {
  byId('stories').replaceChildren(...(batch?.stories ?? []).map(story => storyCard(story, batch, busy, pick, next)));
  byId('earlier').hidden = recent.length === 0;
  byId('recent').replaceChildren(...recent.map(earlier => recentRow(earlier, batch, busy, open)));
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
  return card;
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

function recentRow(earlier, batch, busy, open) {
  const picked = earlier.stories.find(story => story.id === earlier.selectedStoryId);
  const row = fromTemplate('recent-template', {
    '.idea': earlier.idea,
    '.state': picked ? `Picked: ${picked.title}` : 'Nothing picked yet',
  });
  const button = row.querySelector('button');
  button.disabled = busy;
  button.setAttribute('aria-current', String(earlier.id === batch?.id));
  button.addEventListener('click', () => open(earlier));
  return row;
}
