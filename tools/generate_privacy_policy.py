"""Génère docs/privacy-policy.html à partir de app/src/main/res/values/legal.xml.

La politique affichée dans l'appli et celle publiée en ligne (lien demandé par le
Play Store) restent ainsi identiques. À relancer après chaque modification de legal.xml :

    python tools/generate_privacy_policy.py
"""
import html
import re
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "app" / "src" / "main" / "res" / "values" / "legal.xml"
OUTPUT = ROOT / "docs" / "privacy-policy.html"


def load_strings() -> dict[str, str]:
    strings = {}
    for node in ET.parse(SOURCE).getroot().iter("string"):
        text = (node.text or "").replace("\\'", "'").replace('\\"', '"').replace("\\n", "\n")
        strings[node.get("name")] = text
    return strings


def linkify(escaped: str) -> str:
    escaped = re.sub(r"([\w.+-]+@[\w-]+(?:\.[\w-]+)+)", r'<a href="mailto:\1">\1</a>', escaped)
    return re.sub(r"\b((?:policies\.google\.com/privacy|cnil\.fr))", r'<a href="https://\1">\1</a>', escaped)


def render_body(text: str) -> str:
    """Paragraphes séparés par une ligne vide ; lignes « • » converties en liste."""
    parts = []
    for block in text.split("\n\n"):
        lines = [line for line in block.split("\n") if line.strip()]
        if lines and all(line.startswith("• ") for line in lines):
            items = "".join(f"<li>{linkify(html.escape(line[2:]))}</li>" for line in lines)
            parts.append(f"<ul>{items}</ul>")
        else:
            parts.append("<p>" + "<br>".join(linkify(html.escape(line)) for line in lines) + "</p>")
    return "\n".join(parts)


def main() -> None:
    s = load_strings()
    sections = [
        ("privacy_device_title", "privacy_device_body"),
        ("privacy_location_title", "privacy_location_body"),
        ("privacy_third_parties_title", "privacy_third_parties_body"),
        ("privacy_notifications_title", "privacy_notifications_body"),
        ("privacy_rights_title", "privacy_rights_body"),
    ]
    body = "\n".join(
        f"<h2>{html.escape(s[title])}</h2>\n{render_body(s[text])}" for title, text in sections
    )
    page = f"""<!doctype html>
<html lang="fr">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>PositiveActu – {html.escape(s["privacy_title"])}</title>
<style>
  body {{ font-family: system-ui, -apple-system, "Segoe UI", Roboto, sans-serif; line-height: 1.6;
         max-width: 720px; margin: 0 auto; padding: 24px 16px 48px; color: #1b1c1f; background: #f8f9fb; }}
  h1 {{ font-size: 1.6rem; margin-bottom: 0.2rem; }}
  h2 {{ font-size: 1.15rem; margin-top: 2rem; color: #00639b; }}
  .updated {{ color: #5a5f66; font-size: 0.9rem; margin-top: 0; }}
  .summary {{ background: #d4f5e3; border-radius: 12px; padding: 12px 16px; }}
  a {{ color: #00639b; }}
  footer {{ margin-top: 3rem; font-size: 0.85rem; color: #5a5f66; border-top: 1px solid #d0d4da; padding-top: 1rem; }}
  @media (prefers-color-scheme: dark) {{
    body {{ color: #e3e4e8; background: #121316; }}
    h2, a {{ color: #8fcdff; }}
    .updated, footer {{ color: #a9adb4; }}
    .summary {{ background: #1f3a2c; }}
  }}
</style>
</head>
<body>
<h1>PositiveActu – {html.escape(s["privacy_title"])}</h1>
<p class="updated">{html.escape(s["legal_last_update"])}</p>
<div class="summary"><strong>{html.escape(s["privacy_summary_title"])}</strong>
{render_body(s["privacy_summary_body"])}</div>
{body}
<h2>{html.escape(s["legal_notice_title"])}</h2>
{render_body(s["legal_notice_body"])}
<footer>Fichier généré depuis l'application (legal.xml) – même texte que l'écran « À propos et confidentialité ».</footer>
</body>
</html>
"""
    OUTPUT.parent.mkdir(exist_ok=True)
    OUTPUT.write_text(page, encoding="utf-8", newline="\n")
    print(f"Écrit : {OUTPUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
