#!/usr/bin/env python3
import re
from pathlib import Path
from collections import Counter

G, Y, R, C, B, E = "\033[92m", "\033[93m", "\033[91m", "\033[96m", "\033[1m", "\033[0m"

ROOT = Path("app/src/main/java/com/yamraj/real")
UI_DIR = ROOT / "ui"
MAIN_TABS = {"HomeScreen.kt", "LabsScreen.kt", "SettingsScreen.kt"}
DOCK_SCREENS = {
    "LabsScreen.kt", "LabsToolsScreen.kt", "NotesScreen.kt",
    "SettingsScreen.kt", "UtilitiesScreen.kt", "VaultScreen.kt", "JarvisRoomScreen.kt"
}

def header(t):
    print(f"\n{C}{B}=== {t} ==={E}")

issues = 0
warns = 0

# 1. BACK BUTTONS & LABELS
header("1. BACK BUTTONS & LABELS")
for kt in sorted(UI_DIR.rglob("*.kt")):
    text = kt.read_text(encoding="utf-8", errors="ignore")
    lines = text.splitlines()
    rel = kt.name

    for i, line in enumerate(lines, 1):
        # Legacy IconButton
        if rel != "YamrajControls.kt" and "IconButton(" in line:
            print(f"{R}[FIX]{E} {rel}:{i} -> Purana IconButton mila (YamrajGlassBackButton use karo)")
            issues += 1
        # Custom clickable onBack
        if rel != "YamrajControls.kt" and re.search(r"clickable\s*\{[^}]*onBack", line):
            print(f"{R}[FIX]{E} {rel}:{i} -> Custom clickable onBack mila (YamrajGlassBackButton use karo)")
            issues += 1
        # Missing explicit backLabel on YamrajTopBar
        if "YamrajTopBar(" in line and "fun YamrajTopBar" not in line:
            snippet = "\n".join(lines[i-1:i+8])
            if "backLabel" not in snippet and rel not in MAIN_TABS:
                print(f"{R}[FIX]{E} {rel}:{i} -> YamrajTopBar mein 'backLabel' missing hai (default Home aa jayega)")
                issues += 1
        # Sub-screens using "Home"
        if rel not in MAIN_TABS and rel != "YamrajControls.kt":
            if 'backLabel = "Home"' in line or 'YamrajGlassBackButton(label = "Home"' in line:
                print(f"{R}[FIX]{E} {rel}:{i} -> Sub-screen par 'Home' label hai ('Labs' ya 'Settings' hona chahiye)")
                issues += 1
        # Layout trap: GlassBackButton inside Arrangement.Center
        if "YamrajGlassBackButton(" in line and rel != "YamrajControls.kt":
            prev = "\n".join(lines[max(0, i-10):i])
            if "Arrangement.Center" in prev and "Alignment.TopStart" not in "\n".join(lines[i-1:i+6]):
                print(f"{Y}[WARN]{E} {rel}:{i} -> Back button Arrangement.Center block ke paas hai (TopStart pin check karo)")
                warns += 1

if issues == 0 and warns == 0:
    print(f"{G}[OK]{E} Saare back buttons aur labels clean hain.")

# 2. DOCK CLEARANCE (EVERY SCREEN)
header("2. FLOATING DOCK CLEARANCE")
for kt in sorted((UI_DIR / "screens").glob("*.kt")):
    if kt.name not in DOCK_SCREENS:
        continue
    text = kt.read_text(encoding="utf-8", errors="ignore")
    has_nav = "navigationBarsPadding()" in text
    has_pad = "padding(bottom =" in text or "dockClearance" in text
    if has_nav and has_pad:
        print(f"{G}[OK]{E} {kt.name} -> navigationBarsPadding + bottom clearance present")
    else:
        print(f"{R}[FIX]{E} {kt.name} -> Dock clearance missing (nav={has_nav}, bottomPad={has_pad})")
        issues += 1

# 3. SETTINGS PILLARS & DUPLICATES
header("3. SETTINGS PILLARS & DUPLICATES")
sf = UI_DIR / "screens" / "SettingsScreen.kt"
if sf.exists():
    st = sf.read_text(encoding="utf-8", errors="ignore")
    titles = re.findall(r'title\s*=\s*"([^"]{4,})"', st)
    dups = [t for t, c in Counter(titles).items() if c > 1]
    if dups:
        for d in dups:
            print(f"{R}[FIX]{E} SettingsScreen.kt -> Duplicate title: \"{d}\"")
            issues += 1
    else:
        print(f"{G}[OK]{E} Koi duplicate setting title nahi mila.")

    pos_haptics = st.find("Export Haptics JSON")
    pos_motion = st.find("Export Motion JSON")
    pos_ymtheme = st.find("Export .ymtheme")
    pos_lock = st.find("Auth Gate")

    if pos_haptics != -1 and pos_motion != -1 and pos_haptics < pos_motion:
        print(f"{R}[FIX]{E} 'Export Haptics JSON' Motion & Feel se upar (Appearance) mein hai.")
        issues += 1
    elif pos_haptics != -1:
        print(f"{G}[OK]{E} Haptics JSON sahi jagah (Motion & Feel) mein hai.")

    if pos_ymtheme != -1 and pos_lock != -1 and pos_ymtheme > pos_lock:
        print(f"{R}[FIX]{E} '.ymtheme ZIP' Appearance ke bajay Security mein hai.")
        issues += 1
    elif pos_ymtheme != -1:
        print(f"{G}[OK]{E} .ymtheme ZIP sahi jagah (Appearance) mein hai.")

# 4. PLACEMENT CHEAT-SHEET
header("4. PLACEMENT RULES REMINDER")
print(f"  {B}Back Pill:{E}  Main Tabs -> '< Home' | Inside Labs -> '< Labs' | Inside Settings -> '< Settings'")
print(f"  {B}Lock/Empty:{E} Box + statusBarsPadding() + Alignment.TopStart")
print(f"  {B}Identity:{E}   Title, Top Offset, Dock Labels, Status Bar toggle")
print(f"  {B}Appearance:{E} Colors, Dark Mode, Glass/Blur/Shaders, Radius, .ymtheme ZIP")
print(f"  {B}Typography:{E} Global/Slot Fonts, Scale, Spacing, Line Height, Mono Numbers")
print(f"  {B}Motion:{E}     3D Tilt, Duration, Bounce, Motion JSON, SFX JSON, Haptics JSON")
print(f"  {B}Security:{E}   Lock Labs (Auth Gate), Vault, Release Status, Backup")

print(f"\n{B}Summary -> Fixes: {R if issues else G}{issues}{E} | Warnings: {Y if warns else G}{warns}{E}\n")
