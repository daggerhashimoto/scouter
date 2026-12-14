#!/usr/bin/env python3
"""Cuts raw Seeker captures into the setup walkthrough's guide frames (res/drawable-nodpi/guide_*.webp).

Usage, from the repo root:  python3 scripts/guide_frames.py [raw_dir] [preview_dir]
Needs Pillow. Raw captures are full screenshots of a personal phone (status bar, wallet, other apps),
so they are kept out of the repo: by default they are read from cook/raw, which is git-excluded.
They were taken with `adb exec-out screencap -p` on a Seeker (Android 16, 1200 x 2670, dark mode).

Every frame is real pixels from the phone. The only edits are: cropping (status bar, private rows),
stitching captures of one scrolled list (the "Allowed" row of the list after the switch comes from a
third capture at the same rows), painting out the app version line, placing a dialog
or notification card on a flat backdrop so the screen behind it is not shipped, and a blank strip of
the page colour where the status bar was on the App info screens.
Coordinates in GuideScenes.kt are in the 1200 px wide source space, local to each crop."""
import os
import sys
from PIL import Image, ImageDraw

RAW = sys.argv[1] if len(sys.argv) > 1 else 'cook/raw'
PREVIEW = sys.argv[2] if len(sys.argv) > 2 else 'cook/frames'
OUT_MAIN = 'android/app/src/main/res/drawable-nodpi'
OUT_SCANNER = 'android/app/src/scanner/res/drawable-nodpi'
OUT_STORE = 'android/app/src/store/res/drawable-nodpi'
STATUS = 110  # status bar height in px: cropped from every frame
SHIP_W = 1080

for _d in (PREVIEW, OUT_MAIN, OUT_SCANNER, OUT_STORE):
    os.makedirs(_d, exist_ok=True)


def load(name):
    return Image.open(f'{RAW}/{name}.png').convert('RGB')


def save(img, name, out_dir=OUT_MAIN):
    img.save(f'{PREVIEW}/{name}.png')
    h = round(img.height * SHIP_W / img.width)
    img.resize((SHIP_W, h), Image.LANCZOS).save(f'{out_dir}/{name}.webp', 'WEBP', quality=88, method=6)
    print(f'{name} ({os.path.basename(os.path.dirname(os.path.dirname(out_dir)))}): source {img.width}x{img.height}')


def crop(name, top, bottom):
    return load(name).crop((0, top, 1200, bottom))


def on_backdrop(src, box, color, pad_top, pad_bottom, radius=84):
    """Dialog card cut out of a capture along its rounded outline and set on a flat backdrop of the
    capture's own scrim colour, so the dimmed screen behind it (and its neighbours) is not shipped."""
    card = src.crop(box)
    k = 4
    mask = Image.new('L', (card.width * k, card.height * k), 0)
    ImageDraw.Draw(mask).rounded_rectangle((k, k, card.width * k - k - 1, card.height * k - k - 1), radius * k, fill=255)
    mask = mask.resize(card.size, Image.LANCZOS)
    canvas = Image.new('RGB', (1200, card.height + pad_top + pad_bottom), color)
    canvas.paste(card, (box[0], pad_top), mask)
    return canvas


def isolated(img, box, color, radius=84):
    """Same as on_backdrop, but the frame keeps its size and coordinates: everything outside the
    dialog card is painted with the scrim colour."""
    k = 4
    w, h = box[2] - box[0], box[3] - box[1]
    mask = Image.new('L', (w * k, h * k), 0)
    ImageDraw.Draw(mask).rounded_rectangle((k, k, w * k - k - 1, h * k - k - 1), radius * k, fill=255)
    mask = mask.resize((w, h), Image.LANCZOS)
    canvas = Image.new('RGB', img.size, color)
    canvas.paste(img.crop(box), (box[0], box[1]), mask)
    return canvas


def padded(img, pad_top):
    """Blank strip of the page's own colour above a screen, standing in for the cropped status bar."""
    canvas = Image.new('RGB', (img.width, img.height + pad_top), img.getpixel((600, 4)))
    canvas.paste(img, (0, pad_top))
    return canvas


# Display over other apps: the list the app's button lands on, scrolled to Scouter.
top = crop('ov-01-list-top', STATUS, 2570)            # header through the Photos row
tail = crop('ov-02-list-scrolled', 1526, 2054)        # Scouter row and the row after it
ov_list = Image.new('RGB', (1200, top.height + tail.height))
ov_list.paste(top, (0, 0))
ov_list.paste(tail, (0, top.height))
save(ov_list, 'guide_ov_list')
bar = crop('ov-02-list-scrolled', STATUS, 278)        # collapsed app bar, pinned on scroll
save(bar, 'guide_ov_bar')

# One back swipe from Scouter's page lands on this list again, with Scouter now "Allowed". The later
# capture sits 140 px higher on screen; its rows are pixel-identical apart from that word.
ov_listed = ov_list.copy()
ov_listed.paste(crop('ov-05-list-after', 1526 - 140, 2054 - 140), (0, top.height))
ov_listed = ov_listed.crop((0, 1588, 1200, 2988))     # the window the guide leaves the list at
ov_listed.paste(bar, (0, 0))
save(ov_listed, 'guide_ov_listed')

for state, name in (('off', 'ov-03-detail-off'), ('on', 'ov-04-detail-on'), ('locked', 'ovl-03-detail-locked')):
    page = crop(name, STATUS, 2010)
    bg = page.getpixel((100, 1040))
    page.paste(bg, (300, 1078 - STATUS, 900, 1132 - STATUS))  # version line: goes stale, differs per flavor
    save(page, f'guide_ov_{state}')

# The same list while Android's lock on file installs is on (Android 16): Scouter reads "Disabled" and
# its page has the switch greyed out. The later capture sits 11 px lower on screen; the rows above
# Scouter are the same capture as guide_ov_list, so both guides share coordinates.
ov_list_locked = ov_list.copy()
ov_list_locked.paste(crop('ovl-02-list-scrolled', 1526 + 11, 2054 + 11), (0, top.height))
save(ov_list_locked, 'guide_ov_list_locked')

# Accessibility (scanner flavor only): list, service page off and on, and the full-control dialog.
# The service page is only ever seen at its switch. The dialog (screen box 78,490 to 1122,2217) keeps
# the page's coordinates but stands alone on its scrim colour, like the other two dialogs.
save(crop('ax-01-landing', STATUS, 1700), 'guide_ax_list', OUT_SCANNER)
# The list one back swipe returns to, the scanner row now "On": the window the guide left it at.
save(crop('ax-05-list-after', STATUS + 330, STATUS + 330 + 900), 'guide_ax_listed', OUT_SCANNER)
save(crop('ax-02-service-off', STATUS, 1270), 'guide_ax_off', OUT_SCANNER)  # down to the Options heading
save(crop('ax-04-service-on', STATUS, 1270), 'guide_ax_on', OUT_SCANNER)  # same cut as guide_ax_off
# The same list while Android's lock on file installs is on: the scanner row greyed out, "Controlled by
# Restricted Setting". Same cut as guide_ax_list, so the guides share coordinates.
save(crop('rs-01-landing', STATUS, 1700), 'guide_ax_locked', OUT_SCANNER)
save(isolated(crop('ax-03-dialog', STATUS, 2290), (78, 490 - STATUS, 1122, 2217 - STATUS), (11, 13, 14)), 'guide_ax_dialog', OUT_SCANNER)

# Restricted setting: the denial dialog, App info, and its overflow menu.
# Padded to 1400 px tall on its own scrim colour so it fills OverlayTryGuide's 1400 px viewport with
# no bottom seam, while RestrictedGuide and ScannerTryGuide crop cleanly to 1140 px via top = 130.
save(on_backdrop(load('rs-02-after-tap'), (78, 821, 1122, 1886), (11, 13, 14), 167, 168), 'guide_rs_denied')
save(padded(crop('rs-03-appinfo', STATUS, 1320), 60), 'guide_rs_appinfo')  # stops above the usage rows
save(padded(crop('rs-04-menu', STATUS, 1320), 60), 'guide_rs_menu')

# Notifications: Android's prompt and Scouter's own notification, each alone on its scrim colour.
save(on_backdrop(load('nt-01-prompt'), (78, 927, 1122, 1781), (3, 4, 6), 70, 90), 'guide_nt_prompt')
shade_src = load('nt-03-shade-expanded')
tiles = shade_src.crop((0, 130, 1200, 648))        # quick tiles and the panel's top edge (clock row cropped)
card = shade_src.crop((0, 1205, 1200, 1600))       # Scouter's notification only; neighbours are not shipped
shade = Image.new('RGB', (1200, tiles.height + card.height + 240), (15, 20, 22))
shade.paste(tiles, (0, 0))
shade.paste(card, (0, tiles.height))
save(shade, 'guide_nt_shade')

# Welcome (scanner flavor): Scouter's own post open in the X app with the real pill over it, then the
# cards the pill opens. Only the project's own post is on screen; the reply bar and X's tab bar fall below.
wl_post = crop('wl-05-x-post', STATUS, 1240)
save(wl_post, 'guide_wl_post', OUT_SCANNER)                         # the pill announcing the tickers it found
save(crop('wl-06-x-pill', STATUS, 1240), 'guide_wl_pill', OUT_SCANNER)  # the pill settled at the edge, with its count
save(crop('wl-07-x-pick', STATUS, 1240), 'guide_wl_pick', OUT_SCANNER)  # the tokens on screen
save(crop('wl-08-x-card', STATUS, 1240), 'guide_wl_card', OUT_SCANNER)  # one token's card

# Welcome (store / Standard flavor): real clipboard flow on the same post. After tapping Copy, the pill
# pops out with "$TSLAX +2" (pixel-aligned real pill composited onto the identical post capture), then
# retracts to the edge pill before opening "3 tokens in your clipboard".
wl_cb_pill = crop('wl-cb-01-post', STATUS, 1240)
wl_cb_popup = wl_cb_pill.copy()
wl_cb_popup.paste(wl_post.crop((718, 396, 1200, 572)), (718, 396))
save(crop('wl-cb-02-selected', STATUS, 1240), 'guide_wl_cb_select', OUT_STORE)  # post selected + Copy toolbar
save(wl_cb_popup, 'guide_wl_cb_popup', OUT_STORE)                               # pill popping up with "$TSLAX +2"
save(wl_cb_pill, 'guide_wl_cb_pill', OUT_STORE)                                 # quiet pill at the edge
save(crop('wl-cb-03-pick', STATUS, 1240), 'guide_wl_cb_pick', OUT_STORE)        # "3 tokens in your clipboard" picker
save(crop('wl-cb-04-card', STATUS, 1240), 'guide_wl_cb_card', OUT_STORE)        # one token's card matching picker price
