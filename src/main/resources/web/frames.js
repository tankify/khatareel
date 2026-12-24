// Step 5: one picture for every shot.
import { byId, count, fromTemplate, keyed, showButton, showEpisodeTabs, showPicture, updateRows } from './screen.js';

const shotsOf = screenplay => (screenplay?.scenes ?? []).flatMap(scene => scene.shots);

export function drawFrames({ episodes, episode, screenplay, frames, totals }, busy, { choose, draw }) {
  const shots = shotsOf(screenplay);
  const frameOf = shot => frames.find(frame => frame.shotId === shot.id);
  const waiting = shots.filter(shot => !frameOf(shot)?.current).length;
  byId('frame-title').textContent = episode ? `${episode.number}. ${episode.title}` : '';
  byId('frame-count').textContent = shots.length
    ? `${shots.length - waiting} of ${shots.length} pictures ready`
    : screenplay ? 'This episode has no screenplay yet.' : 'Loading.';
  showEpisodeTabs(byId('frame-tabs'), episodes, episode, choose);
  showButton('draw-frames', waiting > 0, busy.part('PICTURES'), `Draw ${count(waiting, 'picture')}`);
  showButton('draw-all-frames', Boolean(screenplay) && totals.shotsToDraw > waiting, busy.all('PICTURES'),
    `Draw all episodes, ${count(totals.shotsToDraw, 'picture')}`);
  updateRows(byId('frames'), shots.map(shot => (
    frameCard(shot, frameOf(shot), busy.part('PICTURES') || busy.task(`shot:${shot.id}`), draw))));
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
  return keyed(card, shot, frame, busy);
}
