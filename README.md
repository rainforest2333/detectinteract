---

## Table of Contents

1. Install and Get Started in 5 Minutes
2. The Four Pockets (Skin Point-and-Click)
3. Searching Other Players' Pockets (Server-Wide Master Switch)
4. Floor Plan & Minimap (Group · Region · Wall · Door)
5. Password Chest
6. Computer (Desktop / Laptop)
7. Voice Recorder
8. Gold Bars & Tray (Holding the Tray · Placing Gold · Taking Gold)
9. Mannequin & Skin
10. Handcuffs & Voting
11. Handcuff Rack
12. Iron Cage
13. `/admin` Identity Management Panel
14. Key & Command Quick Reference
15. FAQ
16. Known Limitations & Uninstall

---

## 1. Install and Get Started in 5 Minutes

### Creative Inventory & Categories

The creative inventory has its own **"DetectInteract"** tab. When you open this tab, two category buttons appear on the **left** side of the screen (styled like vanilla tabs); click one to switch categories:

| Category | Contents |
| --- | --- |
| **Investigation** | Password chest, laptop, desktop computer, voice recorder |
| **Voting Phase** | Mannequin, handcuffs, handcuff rack, iron cage, gold bar, tray |

---

## 2. The Four Pockets (Skin Point-and-Click)

### 1. Entry Button

When you open your own inventory (`E`), the **Pocket button** automatically avoids other elements around the interface:

- **By default it sticks to the right side of the inventory** (4 pixels from the panel). Hovering over it lights up a white border, shows the tooltip "Pocket", and clicking plays the vanilla button sound.
- When you have **status effect icons** (buffs), the button automatically moves **above** the effect icon list so it never overlaps.
- When the window is too narrow to fit: the survival inventory button embeds itself on the **inner right edge**; the creative inventory button moves **below the bottom tab bar**; on an extremely small window it moves to the **top-left corner** of the screen — in any case it never runs off-screen.
- When the **recipe book** is open and the window is too narrow (vanilla hides the whole panel), the button hides along with it.

### 2. Click a Pocket on the Skin

Clicking the button opens the "Pocket" interface: in the center is a **front-facing mannequin of your own skin** (head, torso, both arms, and both legs drawn from the real textures), with **four clickable small squares** on the body:

| Position | Corresponding Pocket |
| --- | --- |
| Left side of the shirt (right side on screen) | Left chest pocket |
| Right side of the shirt (left side on screen) | Right chest pocket |
| Left side of the pants (right side on screen) | Left trouser pocket |
| Right side of the pants (left side on screen) | Right trouser pocket |

- Because you see a **front view**, the player's own left hand appears on the right side of the screen, so the upper and lower pockets are **mirrored**.
- Hovering over an interaction point **highlights it white and shows the pocket name tooltip**; click once to enter.
- There is a "Cancel" at the bottom of the interface, and you can also just press `ESC`.
- The mannequin auto-scales with window height (up to 5×); interaction points remain clickable even on small windows.

### 3. Pocket Storage

Selecting a pocket opens a standalone inventory of **2 rows × 4 columns (8 slots total)**:

- The top half is the 8 pocket slots; the bottom half is your own inventory + hotbar. The style matches a vanilla chest, and the title is the corresponding pocket name.
- The four pockets are **independent of each other** — each stores its own items, and each is a separate 8-slot container.
- **Shift + Click** quickly moves items between your inventory and the pocket.
- Stack limits and item types follow vanilla rules, with no extra restrictions.

### 4. Data Storage

Pocket contents are written into the **world save**:

```
<save>/data/pocket_inspect_pockets.dat
```

- Nothing is lost when you log off, quit the game, or restart the server.
- **Death does not drop pockets** — items in pockets are not scattered on death.
- Data belongs to that save (one shared copy for the whole server, accounted per player UUID); it does not follow you to another save.
- Deleting this `.dat` file clears everyone's pockets (back up before doing so).

---

## 3. Searching Other Players' Pockets (Server-Wide Master Switch)

### Commands (Server / LAN Host / Authorized Admin)

| Command | Effect |
| --- | --- |
| `/search allow` | Enable server-wide pocket searching |
| `/search close` | Disable searching and forcibly close any in-progress search interface |
| `/search status` | Check the current switch state |

- **Disabled by default on install**; everyone can only access their own pockets.
- On a dedicated server, toggling requires **permission level 2 (OP)** for regular players; the single-player and LAN host can toggle anytime.
- The switch state is saved in the world save and persists after restart; a successful toggle **broadcasts a message server-wide**.

### Search Procedure

1. Approach the target player (same dimension, both alive, within vanilla reach distance, about 3–4 blocks).
2. **Right-click the player with your main hand.**
3. The **target's skin mannequin** pops up, titled "Searching XXX's Pockets", with gray hint text "You can look through and take items, but cannot put anything in".
4. Click one of the four pocket points on the target's body to enter; the title becomes "XXX's Left Chest Pocket" and the top-right shows "Take only".

Key rules:

- **You can only take out, not put in** (no framing/planting).
- Walking too far away, the target logging off, you dying or becoming a spectator, or an admin disabling the switch mid-way will **immediately and automatically close** the interface.
- You can only search one person at a time; after closing, right-click again to switch targets.
- Right-clicking a player while holding a **voice recorder** in your main hand will not trigger a search (it is reserved for the recorder); when the target is holding a tray, a right-click aimed **at the tray** prioritizes "Take gold bar" (see Section 8), while aiming at other body parts searches as normal.
- Villagers and monsters are not search targets.

Related messages: "Server-wide pocket search has been disabled" / "Search expired. Please move closer to the target and try again" / "That player is not online".

---

## 4. Floor Plan & Minimap (Group · Region · Wall · Door)

This is the mod's core feature for **venue/story maps**: admins mark out buildings and rooms **in-game**, draw doors and walls, and after uploading, players who **walk into that region** see a **minimap centered on themselves** in the top-right corner, along with the **group name** it belongs to.

### 1. Keys

| Action | Effect |
| --- | --- |
| **Short press M** | Open the floor plan viewer (regular players) |
| **Long press M ≥ 0.55s** | Open the floor plan **editor** (requires permission) |
| `ESC` | Close the interface / cancel in-world point selection and return to the editor |

M is bound by default and can be changed in Options → Controls → the "Miscellaneous" category (key name "Floor Plan"). Pressing M does nothing while another interface is open, the window has lost focus, or an in-world point selection is in progress.

### 2. Player View: Minimap

- The minimap is shown **only while standing inside a region of some group**; outside any region → completely hidden.
- The minimap is fixed in the **top-right corner**, with a max edge length of 54 pixels (auto-hidden if the window is too small); it automatically shifts down to make room when potion effect icons are present.
- Displayed content: **all regions, walls, and doors** of that group (nothing from other groups is ever shown), a **blue player arrow** (rotates in real time with your view, arrow pointing forward), and N/S/W/E direction letters on the four sides.
- Two label lines below the minimap: the first is the **group name** (cyan, auto-truncated with an ellipsis if too long), the second is your **block coordinates**.
- Auto zoom: always keeps you centered, and automatically zooms out to fit the whole group when needed.
- Opening any interface, or hiding the HUD with F1, hides the minimap too.

The full-screen viewer opened by a **short press of M** works the same way: the title shows "Floor Plan · Group Name", and the screen shows that group's complete floor plan, which you can zoom with the scroll wheel and pan by dragging with the right/middle mouse button. When you are in no region, it shows "No current map"; when no floor plan has been uploaded for this dimension yet, it shows "Loading floor plan…".

### 3. Who Can Edit

Editing (long press M) requires **permission level 2 (OP)** or **server host** (in single-player you are the host and can edit anytime). Without permission it prompts "Only admins can edit floor plans" and the interface automatically reverts to view mode.

### 4. Editor Layout

The right-side control panel, from top to bottom:

| Row | Control | Description |
| --- | --- | --- |
| Top | `‹` Group name `›` `+` | Previous/next group, click the group name to rename, `+` to create a new group |
| Second | Region / Wall / Door | Three drawing modes (mutually exclusive; the current mode button is grayed out) |
| Third | "Select Region" | Enter in-world point selection per the current mode (shared by region/wall/door) |
| Fourth | Merge Region / Cancel Merge | Combine two adjacent regions into one |
| Fifth | Region name input + Name | Name the selected region (can be left empty) |
| Sixth | Undo / Remove | Undo up to 32 steps; remove the selected region, wall, or door |
| Bottom | Upload Floor Plan | Save to the world so players in the region can view it |

There are also `‹ ›` buttons at the top of the screen: jump to the **previous/next region** (auto-zooms to align).

### 5. Creating a Group

1. Long press M to enter editing, then click **`+`** on the right (new group).
2. Type a name in "Enter group name" (≤ 32 characters; cannot be all spaces, cannot start or end with a space, cannot contain `§` or control characters, and **cannot share a name with an existing group** — a duplicate name triggers an instant red-text prompt "Group name already exists").
3. Press `Enter` or click "Create". The new group immediately becomes the current editing target, and the status bar shows "Preview updated, not yet uploaded".

- Up to **64 groups** per dimension.
- Use `‹ ›` to cycle through groups; the group name button shows "3/8 · Group Name".
- Clicking the group name button = **rename** the current group (prompt "Group name · Click to rename").

> What a group means: **Whichever region of whichever group you are standing in, you only see all the regions of that group.** So a whole venue is usually made as one group; making "Venue A" and "Venue B" into two groups means players in A are not disturbed by B's map.

### 6. Drawing a Region (Three Steps)

1. Leave the mode on "**Region**" and click "Select Region" — the interface closes and you return to the game view.
2. Aim at the first block and **right-click** to record the **start point** (prompt "Right-click to select the start block", a cyan wireframe appears); then aim at the diagonally opposite block and **right-click** to record the **end point** (prompt "Right-click to select the end point · Left-click to reselect").
3. **Right-click once more to create the region** (prompt "Right-click to create the region · Left-click to reselect"); to change it, **left-click** to clear and reselect, and press `ESC` anytime to return to the editor.

Key points:

- Both the start and end blocks **count as inside the region** (boundaries included); there must be **at least 1 block of thickness in the X and Z directions**, meaning you cannot look straight down a single line (prompt "Please enter valid coordinates; the two ends of X and Z cannot be the same").
- The Y direction takes the lower/higher of the two points, so you can frame multiple floors.
- **Regions at the same height layer cannot overlap**; overlaps are rejected ("Regions at the same height cannot overlap").
- Point selection uses a **block raycast**, so you can select a wall even with entities in between.
- The landing point must be **within the world height range** (outside -2048 to 2047 prompts "Landing point is outside the world height range"), and the absolute coordinate value must not exceed 30 million.

### 7. Drawing Walls & Doors

1. First **left-click to select** a region on the map (the selected region highlights with a blue border).
2. Switch the mode to "**Wall**" or "**Door**".
3. After switching mode, click "Select Region" to enter in-world selection: right-click twice to set the two ends (prompt "Right-click to select the start" → "Right-click to add wall/door · Left-click to reselect"), then a third right-click to submit.

Rules:

- Walls/doors **only store X and Z**; height is ignored, and on the floor plan they are drawn as a line segment.
- **The entire wall segment must fall within the selected region** (it may touch the edge), otherwise it prompts "The two ends of a wall cannot be the same, and the entire segment must lie within the selected region".
- **Doors must run along a wall or the region's outer edge** — doors can only be opened on a wall/outline; otherwise it prompts "The two ends of a door cannot be the same, and the entire segment must run along a wall or region edge".
- **Two doors cannot overlap**; adding one at the same position again prompts "A door has already been added at this position".
- On-map effect: walls are solid line segments; doors are drawn as openings **with a 90° swing arc**; the outline line automatically breaks at a door to leave a doorway.
- **Left-clicking near a wall or door line** on the map selects it (selected turns gold), then click "Remove" to delete just that segment; clicking an empty area of a region selects the region.

### 8. Merge, Name, Undo, Remove

- **Merge regions**: select a region → click "Merge Region" (the button becomes "Cancel Merge") → **left-click the adjacent region** on the map to merge. Only regions **sharing a common edge and overlapping in height** can be merged, otherwise it prompts "Only regions with a common edge and overlapping height can be merged". After merging, both regions' walls are kept; a door that was on an internal seam automatically gets a short wall to support it; the name is taken from the first-selected region, or the other one if the first is empty.
- **Name**: after selecting a region, type a name in the "Region name (can be left empty)" input box and press `Enter` or click "Name". The name is drawn at the center of the region on the map (**region names are not drawn on the minimap to save space** — only outlines are). Names containing `§` or control characters are rejected.
- **Undo**: revert the last edit (including the step before switching groups), up to 32 steps.
- **Remove**: delete the selected region, or only the selected wall/door segment.

### 9. Uploading & Conflict Handling

- During editing, all changes exist only in **your local preview** (the status bar shows "Preview updated, not yet uploaded").
- Click "**Upload Floor Plan**" to write it to the world; on success it prompts "Floor plan uploaded" and all players' minimaps in that dimension update immediately.
- If the server version is no longer the one you were editing when you upload (someone else uploaded first), it prompts "**A newer version has been uploaded; please reload**", and a "Reload" button appears in the top-right. Clicking it asks for confirmation "Discard unsaved changes?" — only confirming discards your local changes and pulls the latest version.
- Closing the interface with unsaved changes pops up a "Discard unsaved changes?" confirmation box.
- If an upload request gets no response for over 5 seconds, it prompts "Upload timed out, please retry"; you can just click again.
- **Switching dimensions automatically closes the floor plan interface**; each dimension's floor plan is saved independently.

Limits (counted per dimension, **all groups share the quota**): up to 64 groups; the regions across all groups total ≤ 64, cuboids total ≤ 128, walls total ≤ 256 segments, doors total ≤ 256 segments; group names and region names are both ≤ 32 characters. **Regions from different groups also cannot overlap at the same height** — one coordinate can only belong to one group.

Data file (stored per dimension):

```
<save>/<dimension directory>/data/pocket_inspect_floor_plan.dat
```

---

## 5. Password Chest

**Crafting**: place in the three rows of a crafting table `iron ingot iron ingot iron ingot` / `iron ingot chest iron ingot` / `iron ingot redstone iron ingot` (7 iron ingots + 1 chest + 1 redstone dust total).

1. **After placing, a "Set Password" interface pops up**: tap the number pad or type **4–8 digits** (may start with 0) with the keyboard, then press "Confirm" to save. If you close the interface early, the placer can right-click again to continue setting it up.
2. **Right-click and enter the password to unlock**: a correct password opens a **27-slot inventory**; a wrong one can be retried. The placer also needs to enter the password; any player who knows the password can open it.
3. After closing the inventory, opening it again still requires the password. The password and contents are saved with the block in the world and persist after a server restart.
4. **In survival mode only the placer can break it**; breaking drops the chest and its inventory, and replacing it requires setting a new password. Hoppers cannot interact with the password chest.

---

## 6. Computer (Desktop / Laptop)

Get a computer from the creative "DetectInteract → Investigation" category; after placing it, **right-click to open the simulated desktop** — both models work identically.

### 1. Basic Operations

| Operation | Usage |
| --- | --- |
| Create / Import | Right-click an empty desktop area: "New Folder", "Upload Image", "Upload Video"; uploading images/videos opens the **local system file picker**, and multiple files can be selected |
| Open / Go back | Double-click to enter a folder or open a file; the `<` in the top-left goes up one level |
| Right-click a file | "Open", "Rename", "Delete" |
| View images | `Ctrl` + scroll wheel to zoom, drag to pan; long images default to width-fit display and scroll vertically; drawn at original pixel resolution, no blurring |
| View videos | Click the picture / play button / Space to play or pause; the progress bar is draggable and jumps on release |
| Save to local | "Save" in the top-right of an image/video preview writes to the game directory's `record/picture/` (images) or `record/video/` (video); isolated instances auto-save to the corresponding `versions/<version>/record/`, and same-name files auto-append `(2)`, `(3)` |

### 2. Shortcut Keys

| Key | Effect |
| --- | --- |
| `Ctrl + Shift + N` | New folder |
| `F2` | Rename the selected item (handled **before the vanilla screenshot key**, so it will not trigger a screenshot) |
| `Delete` | Delete the selected item |
| `Backspace` | Go up one level |
| `Space` | Video play / pause |
| `P` | Set / remove the desktop password |
| `Tab` / `Shift + Tab` | Move focus among the popup's input box, "Confirm", and "Cancel" |
| `Enter` / `Space` | Execute the currently focused button in the popup |
| `ESC` | Close the popup; if none is open, close the interface |

### 3. Popups Are Windows-Style

The new folder, rename, delete confirmation, and unlock/set password windows are all made as **Windows-like light-themed small windows**:

- They have a **title bar + icon + `×` in the top-right** (hovering the `×` turns it red with a white symbol); clicking `×` equals Cancel.
- **Hold the title bar to drag** the popup; it is bounded by the computer window frame and cannot be dragged off-screen.
- "Cancel" and "Confirm/Create/Delete/Save" buttons sit side by side at the bottom-right, with **the default button highlighted in blue**; the delete window deliberately sets its default button to "Cancel" to prevent accidental deletion.
- When the input box is focused, a blue underline appears at the bottom; on error the underline turns red and a red reason is shown below (e.g. "Please enter a valid name; the name cannot contain slashes." / "An item with the same name already exists in this location.").
- While a popup is open, the desktop dims and clicking the desktop has no effect; you must deal with the popup first.
- The password input window has a **number pad**, and you can also type digits directly with the keyboard.

### 4. Format & Capacity Limits

- Images: PNG / JPG / JPEG / BMP, up to 24 megapixels.
- Video: MP4 / MOV encoded with H.264 (single/dual-channel AAC audio tracks can play along with the picture), requiring an available audio output device on the local machine.
- Single file ≤ 32 MiB; per computer ≤ 160 items and ≤ 256 MiB total; file name ≤ 64 characters (no slashes, cannot be `.` or `..`).

### 5. Data Behavior

- **A laptop keeps its contents and password when broken and replaced** (within the same save); **a desktop opens a brand-new desktop when broken and replaced**.
- Original media files are stored in the save directory `detectinteract_media/`; keep the whole save when backing up or migrating.
- When playing online, imported files are uploaded to the server save, and any player who can unlock that computer can open its contents.

---

## 7. Voice Recorder

1. **Hold the voice recorder and right-click** to open the settings interface.
2. Drag **one** audio file into the game window (MP3 / WAV / OGG, **up to 120 seconds**; an overlength file prompts you to trim it first).
3. Adjust **volume %** and **playback speed %**; you can "Preview" / "Stop preview".
4. Click "**Save and Lock**" — the interface clearly states: **once saved, the audio and settings are permanently locked and cannot be modified again**.
5. Afterwards, **holding the recorder and right-clicking** plays the sound to all players **within 6 blocks in the same dimension**; players beyond 6 blocks or in another dimension cannot hear it.

Holding the recorder, right-clicking another player will not be taken over by pocket search, but right-clicking toward a player while holding the recorder itself will not trigger a search either.

---

## 8. Gold Bars & Tray (Holding the Tray · Placing Gold · Taking Gold)

**Obtaining**: Neither has a crafting recipe; take them directly from the creative "DetectInteract → Voting Phase" category.

### 1. The Serving Pose When Holding the Tray

- When holding a **tray** in the **main hand** (alive, non-spectator), both arms automatically **bend forward and hold the tray flat in front of you** — the waiter's serving pose; the effect is identical in first person, third person, and **what others see**.
- While **sneaking (Ctrl)**, the tray lowers with the body and the pose follows.
- While swimming, using an elytra, in a riptide, sleeping, etc., the normal arm pose automatically returns; switching to another item immediately restores it.

### 2. Placing Gold Bars (Done by the Player Holding the Tray)

1. **Tray in main hand + gold bar in off-hand.**
2. **Right-click** (right-clicking air or a block both work): one gold bar from the off-hand is placed onto the tray, one at a time repeatedly.
3. Up to **6 bars** can be placed on a tray; the gold bars are **evenly spaced**; the tray icon in the inventory **changes appearance with the number of bars (0–6)**, and the hover tooltip shows "Gold bars: n / 6".
4. When full, right-clicking prompts "The tray is already full of gold bars"; **in survival/adventure mode each placed bar consumes 1 from the off-hand**, and creative mode consumes nothing.
5. Placing/taking a gold bar is accompanied by a crisp metallic sound.

### 3. Taking Gold Bars (Done by Any Other Player)

- Approach the player holding the tray (within vanilla reach, about 3–4 blocks); **aim the crosshair at the tray itself and right-click** → each time, **1** gold bar is taken into your own inventory, with a pickup sound.
- Rule details:
  - Aiming at **other body parts (head, torso)** and right-clicking does **not** count as taking gold, and goes through the original logic such as pocket search as normal.
  - Right-clicking while **sneaking does not take gold** (prevents misclicks); spectators cannot take.
  - Line of sight must be clear: a wall/block in between means you cannot take it.
  - The tray holder must be in the "holding-tray state" (a live player holding the tray in the main hand) to be taken from.
- When your inventory cannot fit it, it prompts "Inventory full; the gold bar remains on the tray"; when the tray is empty, it prompts "There are no gold bars on the tray".
- **Gold bars travel with the tray item**: putting the tray in a chest, dropping it on the ground, or logging off and back on will not scatter them — whoever ends up holding the tray can keep holding it for others to take from.

### 4. Interaction With Other Features

- While the search switch is on: aiming at the tray and right-clicking = take a gold bar; aiming at the search target's body and right-clicking = search pockets as normal; the two do not interfere.
- The tray only accepts gold bars; right-clicking with another item in the off-hand places nothing.
- Great for "auction / bribery / payday" style scenarios: one person walks around holding the tray while the others come up one by one to take.

---

## 9. Mannequin & Skin

Hold a "Mannequin" and right-click the ground to place it:

- The model is **the same size as a player**, defaults to the Steve appearance, and **faces the direction of the placer**.
- **Right-click the mannequin** to open the "Set Mannequin" interface:
  - Enter a **Minecraft player ID or UUID** to look up and apply that player's premium skin;
  - or click "Select Skin PNG" / **drag a skin PNG directly into the window** (supports 64×64 and 64×32);
  - choose **arms: Auto / Wide / Slim**; click "Apply Settings" to save.
  - **Skin changes are visible to all players**, and settings persist after a server restart.
- **Sneak + Left-click** to retract the mannequin.
- The mannequin interface also has a "**Bind Identity**" button, used together with the `/admin` identity system (see Section 13).

---

## 10. Handcuffs & Voting

Hold **handcuffs** and right-click a mannequin: the mannequin's **hands reach forward and are cuffed**; right-click again to remove the cuffs. The visibility rule is a core design of this mod:

| Who's Looking | What They See | Can They Remove? |
| --- | --- | --- |
| The cuffing operator themselves | Cuffed appearance | ✅ |
| Players in creative/spectator mode | Cuffed appearance | ✅ |
| **Other players in survival mode** | **Normal mannequin; cannot see the cuffs** | ❌ (clicking does nothing) |

- After cuffing, if **no one removes them within 5 seconds**, the mannequin **automatically returns to normal** (this is also the trigger point for vote counting; see Section 13).

---

## 11. Handcuff Rack

**Crafting**: place 7 iron ingots in a crafting table — 3 across the first row, 1 on each side of the second and third rows (`III / I·I / I·I`).

- After placing, it is **a rod standing on a support post**; **placing more next to it automatically extends the rod**, joining into one long rod, with **support posts only at the two ends** and the middle left hanging.
- Breaking one section makes the remainder re-evaluate the connection and refresh the end supports.
- **Right-click the rod** to **hang the handcuffs you are holding** on it (hung vertically, ring over the rod); right-click the same spot again to **take them down**.
- **Each rod can hold up to 3 pairs of handcuffs.**

---

## 12. Iron Cage

Get an "Iron Cage" from the creative "DetectInteract → Voting Phase" category and right-click the ground to place it:

- A cube cage **1 block wide and 2 blocks tall**: it needs one air block on the ground and one above to be placed (it cannot be placed if the space above is blocked).
- **The door automatically faces the placer**: whichever direction you face when placing, the door is on your side.
- **Right-click the cage** to open/close the iron door on the front (the upper and lower halves move together, with iron door open/close sounds); if an entity (player, creature) blocks the door's open/close position, it **cannot open**, and will not cut or trap the creature. In spectator mode, or without block-modification permission, right-clicking does nothing.
- The upper half's front keeps a **fixed opening of about half a block square**; opening or closing the door does not affect it — you can observe or pass items from outside.
- **It must be mined with a pickaxe** to drop anything (bare hands or other tools drop nothing), dropping one iron cage item.
- Breaking either the upper or lower section makes the whole group disappear; after replacing it you must decide the facing again, and the door's open/close state is not preserved.
- No survival crafting recipe; creative only. Pistons cannot push it.

---

## 13. `/admin` Identity Management Panel

An OP types **`/admin`** to open the management panel, which has four entries:

| Button | Effect |
| --- | --- |
| Set Identity | Enter an **online player's ID (or UUID)** on the server + an **identity name**, then click "Complete Registration" |
| View Votes | List **each player's vote count**: **0 votes marked green, votes marked red**, with the registered identity noted in the row |
| Reset Player Identities | **Clear all identity registrations, mannequin bindings, and voting results** |
| Reset Vote Results | Clear only the vote counts, keeping identity registrations |

### Identity Rules

- If the target is not online, it prompts "That player cannot be found on the server"; if the identity name is invalid, it prompts "Invalid identity name".
- A player with a registered identity **permanently shows the identity name above their head**; the identity is saved with the world save, still shows after reconnecting or restarting the server, and reconnecting auto-syncs to show others' overhead identities.

### Voting Rules

- **A takes handcuffs and cuffs the mannequin bound to B**, and **waits the full 5 seconds for it to auto-recover** — the moment of recovery counts as **A casting 1 vote for B**.
- **Removing within 5 seconds does not count**; only the auto-recovery counts.
- Only mannequins bound to a registered identity participate in counting; both the cuffing operator and the voted player must have corresponding identities for it to count.
- Clicking a player shows **who voted for them** (also showing the voter's identity name).

---

## 14. Key & Command Quick Reference

### Keys & Mouse

| Action | Context | Effect |
| --- | --- | --- |
| `M` (short press) | In-game | View floor plan (also the source of the top-right minimap while standing in a region) |
| `M` (long press ≥0.55s) | In-game, requires OP/host | Edit floor plan |
| `ESC` | During in-world selection | Cancel selection and return to the editor |
| Right-click / Left-click | During in-world selection | Right-click to select/submit, left-click to reselect |
| Right-click | Main-hand tray + off-hand gold bar | Place 1 gold bar on the tray (max 6) |
| Right-click | Crosshair aimed at a tray someone is holding | Take 1 gold bar from the tray (no effect while sneaking) |
| `P` | Computer desktop | Set / remove the desktop password |
| `F2` | Computer desktop | Rename the selected item |
| `Ctrl+Shift+N` | Computer desktop | New folder |
| `Delete` | Computer desktop | Delete the selected item |
| `Tab` | Computer popup | Move focus among input / confirm / cancel |
| Right-click | Player (while search is enabled) | Search pockets |
| Sneak + Left-click | Mannequin | Retract the mannequin |

### Commands

| Command | Permission | Effect |
| --- | --- | --- |
| `/search allow` | OP 2 / Host | Enable server-wide pocket search |
| `/search close` | OP 2 / Host | Disable search and kick out any in-progress search interface |
| `/search status` | Anyone | Check the current switch state |
| `/admin` | OP / Host | Open the identity management & voting panel |

---

## 15. FAQ

**Q: There's no pocket button in my inventory?**
The server side (LAN host included) must also have this mod + Fabric API installed. If you only install the client and connect to a server without the mod, the button will not appear.

**Q: Pressing M says "This server does not support floor plans"?**
The server does not have this mod installed. Floor plan data is saved and distributed by the server; installing the mod on the client alone is useless.

**Q: I'm standing in a region but there's no minimap in the top-right?**
Check in order: Has the floor plan been **uploaded** (if the admin doesn't click upload, it's just a local preview) → are you in **this dimension** (floor plans are independent per dimension) → are you **inside the region** (standing outside, or with Y beyond the region's height range, won't show) → have you pressed F1 to hide the HUD, or is another interface open → is the window too small (auto-hidden if too small).

**Q: I can't enter edit mode by long-pressing M?**
Editing requires permission level 2 (OP) or host. It will prompt "Only admins can edit floor plans".

**Q: A door won't draw, prompting "Doors must run along a wall or region edge"?**
A door must attach to a wall segment or the region's outer outline; it cannot land on empty ground in the middle of a region. Draw the wall first, then draw the door along the same line; or align the door's two ends to the region border.

**Q: A wall won't draw, prompting "The entire segment must lie within the selected region"?**
First confirm you left-clicked the region (the region turns blue), and that both ends of the wall fall within that region's X/Z range (they may touch the edge). Going outside the region won't work.

**Q: Two rooms won't merge?**
Only two regions **sharing a common edge and overlapping in height** can be merged; separated by a corridor or by non-overlapping floors won't work. You can draw a transition region first, or undo and redraw them as adjacent.

**Q: Others can't see my edited map / I can't open the editor?**
You must click "Upload Floor Plan". Seeing "A newer version has been uploaded; please reload" means there's a version conflict between admins; click "Reload" to pull the latest (your unsaved changes will be discarded).

**Q: Right-clicking a player does nothing?**
Troubleshoot in order: is `/search status` on → are you in the same dimension → are you close enough → are you in spectator mode → are you holding a voice recorder (it occupies right-click) → is the target a player. If the target is holding a tray, check whether the crosshair is aimed at the tray (at the tray = take gold; at the body = search).

**Q: Others can't hear the recording?**
It only plays to players **in the same dimension and within 6 blocks**; confirm the volume is not 0 and that the other client has an available audio output.

**Q: Others can't see the mannequin skin I changed?**
Skins are synced to everyone; not seeing it is usually a version mismatch; confirm everyone installed the same jar.

**Q: Why can't others see the handcuffs on a cuffed mannequin?**
This is by design (see the table in Section 10), for scenarios where "only the people involved and the referee know".

**Q: Why wasn't my vote counted?**
Check: are both identities registered → is the mannequin bound to an identity → did it wait the full 5 seconds to auto-recover (removing early doesn't count).

**Q: Will the gold bars on a tray be lost?**
No. Gold bars are stored in the tray item itself; putting it in a chest, dropping it, or restarting the server all keep it with the tray; they only disappear together if the tray itself is destroyed.

**Q: Why does placing a gold bar not consume the one in my off-hand?**
You're in creative mode — placing gold bars in creative consumes nothing; survival/adventure deducts normally.

**Q: Why can't I take a gold bar by right-clicking the tray?**
Check: is the other player **holding the tray in the main hand** and alive → are you **sneaking** (sneaking doesn't take gold) → are you within reach and is your line of sight blocked by a block → are you in spectator mode.

**Q: Do gold bars / the tray have crafting recipes?**
No; you can only get them from the creative "DetectInteract → Voting Phase" category.

**Q: Is Chinese / English supported**
Interface text automatically switches with the game language (Chinese / English).

---

## 16. Known Limitations & Uninstall

- While the search switch is on, right-clicking a player with the main hand is occupied by the pocket feature, which may conflict with other mods' player right-click interactions.
- You can only search online players; only one pocket interface can be open at a time.
- Pockets are fixed at 4 × 8 slots and are not configurable for now.
- Spectator mode cannot initiate or continue a search, cannot enter floor plan editing, and cannot take gold from a tray.
- The tray only stores gold bars (max 6) and cannot hold other items; the tray's stack limit is 1.
- Floor plans are independent per **dimension**; the minimap appears only **while standing in a region** and cannot be forced to always show.
- Region names are not drawn on the minimap (only on the editor/full-screen map); the group name and coordinates are shown below the minimap.
- A desktop computer does not keep data when broken and replaced (a laptop does) — a known design difference.
- Computer uploads go through the server, and large files are subject to the 32 MiB per file / 256 MiB per machine limits.

Uninstalling: first empty the password chests, collect the handcuffs hanging on racks, export the media on computers, and take back the gold bars on trays (just put them in a chest); back up the save, then remove the jar from `mods`. To clean up mod data, delete:

```
<save>/data/pocket_inspect_pockets.dat
<save>/<dimension directory>/data/pocket_inspect_floor_plan.dat
<save>/detectinteract_media/
```

---

*Companion document: [Multiplayer Test Checklist](联机测试清单.md). The mod can be downloaded from the "Assets" section on the right side of the page; on mobile, tap "Assets" to open it.*
