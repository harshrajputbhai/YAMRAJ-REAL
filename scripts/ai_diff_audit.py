#!/usr/bin/env python3
import os, json, subprocess, urllib.request, urllib.error

RULES = """You are an automated UI & Architecture Auditor for the YAMRAJ Android (Jetpack Compose) app.
Review ONLY the provided git diff and flag real issues against these rules:
1. Back Navigation: Must use YamrajGlassBackButton / YamrajTopBar with explicit backLabel ("Home" for main tabs, "Labs" inside Labs, "Settings" inside Settings). Flag legacy IconButton or custom clickable { onBack() }.
2. Lock / Empty States: Back button should stay pinned top-left (Box + statusBarsPadding + Alignment.TopStart), not inside Arrangement.Center.
3. Floating Dock Clearance: Scrollable screens must keep navigationBarsPadding() and bottom padding / dockClearance so content isn't hidden behind ElasticDock.
4. Settings Pillars:
   - Identity: Title, Top Offset, Dock Labels, Status Bar toggle
   - Appearance: Colors, Dark Mode, Glass/Blur/Shaders, Radius, .ymtheme ZIP
   - Typography: Fonts, Scale, Spacing, Line Height, Mono Numbers
   - Motion & Feel: 3D Tilt, Duration, Bounce, Motion JSON, SFX JSON, Haptics JSON
   - Security: Lock Labs (Auth Gate), Vault, Release Status, Backup
5. Duplicates / Dead Modules: Flag duplicate setting titles or any re-introduced OSINT / Hacking Room / GeckoView references.

Output format (concise Markdown):
- Start with overall status: PASS or REVIEW NEEDED.
- Bullet list of specific issues (file + line/context + why + suggested fix).
- If everything in the diff follows the rules, just say PASS with a 1-line summary."""

def get_diff():
    try:
        r = subprocess.run(
            ["git", "diff", "HEAD~1", "HEAD", "--", "app/src/"],
            capture_output=True, text=True, timeout=20
        )
        diff = r.stdout.strip()
    except Exception:
        diff = ""
    if not diff:
        r = subprocess.run(
            ["git", "show", "--stat", "--patch", "HEAD", "--", "app/src/"],
            capture_output=True, text=True, timeout=20
        )
        diff = r.stdout.strip()
    return diff[:18000]

def post_json(url, payload, headers):
    req = urllib.request.Request(
        url,
        data=json.dumps(payload).encode("utf-8"),
        headers={"Content-Type": "application/json", **headers},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=45) as resp:
        return json.loads(resp.read().decode("utf-8"))

def call_gemini(key, prompt):
    url = f"https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key={key}"
    data = post_json(url, {"contents": [{"parts": [{"text": prompt}]}]}, {})
    return data["candidates"][0]["content"]["parts"][0]["text"]

def call_groq(key, prompt):
    url = "https://api.groq.com/openai/v1/chat/completions"
    data = post_json(
        url,
        {
            "model": "llama-3.3-70b-versatile",
            "messages": [{"role": "user", "content": prompt}],
            "temperature": 0.1,
        },
        {"Authorization": f"Bearer {key}"},
    )
    return data["choices"][0]["message"]["content"]

def write_summary(md):
    print(md)
    summary_path = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary_path:
        with open(summary_path, "a", encoding="utf-8") as f:
            f.write("## YAMRAJ AI Diff Audit\n\n" + md + "\n")

def main():
    diff = get_diff()
    if not diff:
        write_summary("**SKIP:** No `app/src/` code changes in this commit.")
        return

    gemini_key = os.environ.get("GEMINI_API_KEY", "").strip()
    groq_key = os.environ.get("GROQ_API_KEY", "").strip()
    prompt = f"{RULES}\n\n---\nGIT DIFF:\n```diff\n{diff}\n```"

    if not gemini_key and not groq_key:
        write_summary("**SKIP:** Neither `GEMINI_API_KEY` nor `GROQ_API_KEY` is set in GitHub Secrets.")
        return

    try:
        if gemini_key:
            result = call_gemini(gemini_key, prompt)
        else:
            result = call_groq(groq_key, prompt)
        write_summary(result)
    except urllib.error.HTTPError as e:
        write_summary(f"**WARN:** AI API error ({e.code}): {e.reason}")
    except Exception as e:
        write_summary(f"**WARN:** Audit skipped due to error: {e}")

if __name__ == "__main__":
    main()
