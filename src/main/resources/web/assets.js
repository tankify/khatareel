// Step 4: one fixed look for every character, place and prop.
import { byId, fromTemplate, showPicture } from './screen.js';

const GROUPS = [['CHARACTER', 'Characters'], ['PLACE', 'Places'], ['PROP', 'Props']];

export function drawAssets({ assets, assetDraft, busy, looping }, actions) {
  const missing = assets.filter(asset => !asset.picture).length;
  const open = assets.filter(asset => !asset.locked && asset.picture).length;
  const allLocked = assets.length > 0 && assets.every(asset => asset.locked);

  const find = byId('find-assets');
  find.textContent = assets.length ? 'Find again' : 'Find characters, places and props';
  find.classList.toggle('quiet', assets.length > 0);
  find.disabled = busy;
  toggle('draw-assets', missing > 0, busy, `Draw ${missing} missing`);
  toggle('lock-assets', open > 0, busy, `Lock ${open} drawn`);
  toggle('to-frames', allLocked, busy, 'All locked. Continue to pictures');
  byId('stop-assets').hidden = !looping;

  byId('assets').replaceChildren(...GROUPS.flatMap(([type, title]) => {
    const group = assets.filter(asset => asset.type === type);
    if (!group.length) return [];
    const block = fromTemplate('asset-group-template', { h2: title });
    block.querySelector('.cards').append(...group.map(asset => (
      assetDraft?.id === asset.id ? editor(assetDraft, busy, actions) : card(asset, busy, actions))));
    return [block];
  }));
}

function toggle(id, visible, busy, text) {
  const button = byId(id);
  button.hidden = !visible;
  button.disabled = busy;
  button.textContent = text;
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
  return element;
}

function stateOf(asset) {
  const version = asset.version > 1 ? `, version ${asset.version}` : '';
  if (asset.locked) return `Locked${version}`;
  return (asset.picture ? 'Check the picture, then lock it' : 'No picture yet') + version;
}

/** Typed text goes straight into the draft, so it survives a failed save. */
function editor(draft, busy, { save, cancel }) {
  const element = fromTemplate('asset-editor-template', { h3: draft.name });
  element.querySelector('.note').hidden = !draft.locked;
  for (const field of ['label', 'look']) {
    const input = element.querySelector(`[name="${field}"]`);
    input.value = draft[field];
    input.addEventListener('input', () => { draft[field] = input.value; });
  }
  element.querySelector('[type="submit"]').disabled = busy;
  element.querySelector('.cancel').disabled = busy;
  element.querySelector('.cancel').addEventListener('click', cancel);
  element.addEventListener('submit', event => {
    event.preventDefault();
    save();
  });
  return element;
}
