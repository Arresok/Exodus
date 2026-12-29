// Fixes Sable's "Sub-Level Settings..." button overflowing OptionsScreen header onto "Music" slider
const $SableOptInitPost = Java.loadClass('net.neoforged.neoforge.client.event.ScreenEvent$Init$Post');
const $SableAbstractWidget = Java.loadClass('net.minecraft.client.gui.components.AbstractWidget');

function _sableRectsOverlap(ax, ay, aw, ah, bx, by, bw, bh, pad) {
    return ax < bx + bw + pad && ax + aw + pad > bx && ay < by + bh + pad && ay + ah + pad > by;
}

NativeEvents.onEvent($SableOptInitPost, (event) => {
    try {
        let screen = event.getScreen();
        if (!screen) return;
        let simpleName = String(screen.getClass().getSimpleName());
        if (simpleName !== 'OptionsScreen') return;

        let listeners = event.getListenersList();
        if (!listeners) return;

        let widgets = [];
        let subBtn = null;
        let size = listeners.size();
        for (let i = 0; i < size; i++) {
            let l = listeners.get(i);
            if (!(l instanceof $SableAbstractWidget)) continue;
            widgets.push(l);
            if (subBtn === null) {
                let msg = l.getMessage();
                if (msg && String(msg.getString()).indexOf('Sub-Level') !== -1) {
                    subBtn = l;
                }
            }
        }
        if (subBtn === null) return;

        let bx = subBtn.getX();
        let by = subBtn.getY();
        let bw = subBtn.getWidth();
        let bh = subBtn.getHeight();

        let overlaps = false;
        for (let i = 0; i < widgets.length; i++) {
            let w = widgets[i];
            if (w === subBtn || !w.visible) continue;
            if (_sableRectsOverlap(bx, by, bw, bh, w.getX(), w.getY(), w.getWidth(), w.getHeight(), 1)) {
                overlaps = true;
                break;
            }
        }
        if (!overlaps) return;

        let sw = screen.width;
        let sh = screen.height;
        let candidates = [
            [sw - bw - 8, sh - bh - 6],
            [sw - bw - 8, 6],
            [8, sh - bh - 6]
        ];

        let target = candidates[1];
        for (let c = 0; c < candidates.length; c++) {
            let cx = candidates[c][0];
            let cy = candidates[c][1];
            let hit = false;
            for (let i = 0; i < widgets.length; i++) {
                let w = widgets[i];
                if (w === subBtn || !w.visible) continue;
                if (_sableRectsOverlap(cx, cy, bw, bh, w.getX(), w.getY(), w.getWidth(), w.getHeight(), 2)) {
                    hit = true;
                    break;
                }
            }
            if (!hit) {
                target = candidates[c];
                break;
            }
        }

        subBtn.setPosition(target[0], target[1]);
    } catch (ignored) {
    }
});
