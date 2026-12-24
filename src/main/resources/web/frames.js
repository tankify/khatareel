// Step 5: one picture for every shot.
import { byId, episodeTabs, fromTemplate, showPicture } from './screen.js';

const shotsOf = screenplay => (screenplay?.scenes ?? []).flatMap(scene => scene.shots);

/** Shots without a picture, or with one that no longer fits the shot or its assets. */
export function shotsToDraw(screenplay, frames) {
  return shotsOf(screenplay).filter(shot => !frames.find(frame => frame.shotId === shot.id)?.current);
}

export function drawFrames({ episodes, episode, screenplay, frames, busy, looping }, { choose, draw }) {
  const shots = shotsOf(screenplay);
  const waiting = shotsToDraw(screenplay, frames).length;
  byId('frame-title').textContent = episode ? `${episode.number}. ${episode.title}` : '';
  byId('frame-count').textContent = shots.length
    ? `${shots.length - waiting} of ${shots.length} pictures ready`
    : 'This episode has no screenplay yet.';
  byId('frame-tabs').replaceChildren(...episodeTabs(episodes, episode, busy, choose));
  const all = byId('draw-frames');
  all.hidden = waiting === 0;
  all.disabled = busy;
  all.textContent = `Draw ${waiting} ${waiting === 1 ? 'picture' : 'pictures'}`;
  byId('stop-frames').hidden = !looping;
  byId('frames').replaceChildren(...shots.map(shot => (
    frameCard(shot, frames.find(frame => frame.shotId === shot.id), busy, draw))));
}

function frameCard(shot, frame, busy, draw) {
  const card = fromTemplate('frame-template', {
    h3: `Shot ${shot.number}, ${shot.seconds} s`,
    '.action': shot.action,
    '.line': shot.line ? `${shot.speaker}: “${shot.line}”` : '',
  });
  card.querySelector('.line').hidden = !shot.line;
  card.querySelector('.note').hidden = !frame || frame.current;
  showPicture(card, frame?.picture, shot.action);
  const button = card.querySelector('button');
  button.textContent = frame ? 'Draw again' : 'Draw';
  button.disabled = busy;
  button.addEventListener('click', () => draw(shot));
  return card;
}
