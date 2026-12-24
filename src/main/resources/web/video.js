// Step 7: the finished video of one episode.
import { byId, clock, episodeTabs } from './screen.js';

export function drawVideo({ episodes, episode, video, job, busy, readOnly }, { choose }) {
  byId('video-title').textContent = episode ? `${episode.number}. ${episode.title}` : '';
  byId('video-tabs').replaceChildren(...episodeTabs(episodes, episode, busy, choose));
  byId('video-state').textContent = describe(video, Boolean(job));

  const make = byId('make-video');
  make.hidden = readOnly || !video || video.current;
  make.disabled = busy || Boolean(job);
  make.textContent = video?.file ? 'Make it again' : 'Make this video';

  const player = byId('player');
  player.hidden = !video?.file;
  const download = byId('download-video');
  download.hidden = !video?.file;
  if (!video?.file) return;
  const address = `/api/videos?name=${encodeURIComponent(video.file)}`;
  if (player.getAttribute('src') !== address) player.setAttribute('src', address);
  download.href = address;
  download.download = `Episode ${episode.number} - ${episode.title.replace(/[^\p{L}\p{M}\p{N} ]/gu, '')}.mp4`;
}

function describe(video, isBeingMade) {
  if (!video) return '';
  if (isBeingMade) return 'KathaReel is working on it. You can leave this page; the work goes on.';
  if (video.current) return `Ready, ${clock(video.milliseconds)} long.`;
  if (video.file) return `This video is out of date, because the episode changed. ${video.missing}`;
  return `No video yet. One click draws and records what is missing, then makes it. ${video.missing}`;
}
