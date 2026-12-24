// Step 4: one fixed look for every character, place and prop.
import { byId, count, fromTemplate, keyed, showButton, showPicture, updateRows } from './screen.js';

const GROUPS = [['CHARACTER', 'Characters'], ['PLACE', 'Places'], ['PROP', 'Props']];

export function drawAssets({ assets, assetDraft }, busy, actions) {
  const missing = assets.filter(asset => !asset.picture).length;
  const open = assets.filter(asset => !asset.locked && asset.picture).length;
  const allLocked = assets.length > 0 && assets.every(asset => asset.locked);

  const working = busy.all('LOOKS');
  showButton('find-assets', true, working || busy.task('find'), assets.length ? 'Find again' : 'Find characters, places and props');
  byId('find-assets').classList.toggle('quiet', assets.length > 0);
  showButton('draw-assets', missing > 0, working, `Draw ${count(missing, 'missing look')}`);
  showButton('lock-assets', open > 0, busy.task('lock'), `Lock ${count(open, 'drawn look')}`);
  showButton('to-frames', allLocked, false, 'All locked. Continue to pictures');

  const groups = GROUPS.filter(([type]) => assets.some(asset => asset.type === type));
  const list = byId('assets');
  updateRows(list, groups.map(([type, title]) => keyed(fromTemplate('asset-group-template', { h2: title }), type)));
  groups.forEach(([type], index) => {
    updateRows(list.children[index].querySelector('.cards'), assets.filter(asset => asset.type === type).map(asset => (
      assetDraft?.id === asset.id
        ? editor(assetDraft, actions)
        : card(asset, working || busy.task(`asset:${asset.id}`), actions))));
  });
}

function card(asset, busy, { edit, draw, lock }) {
  const element = fromTemplate('asset-template', {
    h3: asset.name,
    '.state': stateOf(asset),
    '.look': asset.look,
  });
  element.classList.toggle('locked', asset.locked);
  showPicture(element, asset.picture, asset.name);
  const buttons = {
    '.draw': { visible: !asset.locked, text: asset.picture ? 'Draw another' : 'Draw', action: () => draw(asset) },
    '.lock': { visible: !asset.locked && asset.picture, text: 'Lock', action: () => lock(asset) },
    '.edit': { visible: true, text: asset.locked ? 'Change look' : 'Edit look', action: () => edit(asset) },
  };
  for (const [selector, { visible, text, action }] of Object.entries(buttons)) {
    const button = element.querySelector(selector);
    button.hidden = !visible;
    button.textContent = text;
    button.disabled = busy;
    button.addEventListener('click', action);
  }
  return keyed(element, asset, busy);
}

function stateOf(asset) {
  const version = asset.version > 1 ? `, version ${asset.version}` : '';
  if (asset.locked) return `Locked${version}`;
  return (asset.picture ? 'Check the picture, then lock it' : 'No picture yet') + version;
}

/** Typed text goes straight into the draft, so it survives a failed save. */
function editor(draft, { save, cancel }) {
  const element = fromTemplate('asset-editor-template', { h3: draft.name });
  element.querySelector('.note').hidden = !draft.locked;
  for (const field of ['label', 'look']) {
    const input = element.querySelector(`[name="${field}"]`);
    input.value = draft[field];
    input.addEventListener('input', () => { draft[field] = input.value; });
  }
  element.querySelector('.cancel').addEventListener('click', cancel);
  element.addEventListener('submit', event => {
    event.preventDefault();
    save();
  });
  return keyed(element, 'editor', draft.id);
}
