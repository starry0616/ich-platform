---
name: se-diagram-design
description: Design, generate, and inspect Software Engineering academic diagrams (UML use-case diagrams with include relationships, GB/T 1526-1989 single-entry single-exit unit flowcharts, 3-tier functional hierarchy charts, and layered B/S architecture diagrams) for the ICH graduation thesis using editable SVG rendered to 300 DPI PNG via local headless Chrome. Use together with paper-figures-tables for thesis diagram creation and quality audits.
---

# Software Engineering Diagram Design

Produce crisp, editable, university-compliant Software Engineering diagrams grounded strictly in verified project facts from `ich-project-analysis` and `database-er-design`.

## Supported Diagram Types

- **UML Use-Case Diagrams (Ch3):** One primary diagram per role (`普通用户`, `代表性传承人`, `平台管理员`) plus dedicated refinement diagrams using standard stick-figure actors, oval use cases, and dashed `<<include>>` arrows. Do not mix DFD and Use-Case notations in the same Chapter 3 functional modeling section.
- **3-Tier Functional Module Hierarchy (Ch4):** Strictly 3 layers (Platform root → 6 core functional modules → leaf sub-functions) with clean orthogonal trunk connectors.
- **Layered B/S Architecture (Ch4):** 4 horizontal tiers (Vue 3 SPA → Spring MVC/Security → 10 Service modules → MyBatis-Plus / MySQL 8.0 & H2 / local media / optional OpenAI-compatible LLM) + vertical Security/Audit bar. Zero unimplemented middleware.
- **GB/T 1526—1989 Unit Flowcharts (Ch4):** One diagram per unit business function; strictly one top entry (`开始`) and one bottom exit (`结束`); standard symbols (stadium, parallelogram, rectangle, diamond with explicit `是/否` or `case` branch labels). Never cram all admin functions into a single flat flowchart.

## Production & QA Workflow

1. Read [references/diagram-standards.md](references/diagram-standards.md) for exact stroke/font/width rules.
2. Author editable SVG sources and render to 300 DPI PNG via local Google Chrome headless (`--headless=new --force-device-scale-factor=3 --hide-scrollbars`) — zero paid tools, zero baked-in `图X-X` titles inside graphics.
3. Visually inspect every rendered PNG at 100% zoom via `view_image` to confirm zero overlapping labels, zero clipped diamonds/boxes, and zero unintended crossings.
4. Run the automated figure diagnostics script across standalone exports (`论文配图/`) and embedded DOCX images:

```bash
python .agents/skills/se-diagram-design/scripts/check_thesis_figures.py --fig-dir 论文配图 --docx "<path-to-thesis.docx>"
```

Coordinate with `paper-figures-tables` for caption quality and publication QA.
