// Step 7: the finished video of one episode.
import { byId, clock, showButton, showEpisodeTabs } from './screen.js';

export function drawVideo({ episodes, episode, video, totals }, busy, readOnly, { choose }) {
  const working = busy.part('VIDEOS');
  byId('video-title').textContent = episode ? `${episode.number}. ${episode.title}` : '';
  showEpisodeTabs(byId('video-tabs'), episodes, episode, choose);
  byId('video-state').textContent = describe(video, working);
  const waiting = video && !video.current ? 1 : 0;
  showButton('make-video', waiting > 0 && !readOnly, working, video?.file ? 'Make it again' : 'Make this video');
  showButton('make-all-videos', Boolean(video) && totals.videosToMake > waiting && !readOnly, busy.all('VIDEOS'),
    `Make all missing videos, ${totals.videosToMake}`);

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
  if (!video) return 'Loading.';
  if (isBeingMade) return 'KathaReel is working on it. You can leave this page; the work goes on.';
  if (video.current) return `Ready, ${clock(video.milliseconds)} long.`;
  if (video.file) return `This video is out of date, because the episode changed. ${video.missing}`;
  return `No video yet. One click draws and records what is missing, then makes it. ${video.missing}`;
}
