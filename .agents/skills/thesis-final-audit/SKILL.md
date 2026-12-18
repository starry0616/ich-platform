---
name: thesis-final-audit
description: Perform chapter-by-chapter final acceptance audits of the ICH graduation thesis DOCX against Yuxi Normal University's school guides (论文写作1, 论文写作2-关键章节参考, 论文写作2-分析设计实现参考, 写作要求, 格式模板), verifying technical truthfulness against real project source code, SQL DDL, and automated test reports. Strictly read-only; never edits the thesis or project code during an audit.
---

# Thesis Final Audit

Run an end-to-end, evidence-backed graduation thesis acceptance audit combining deterministic DOCX/SQL/code checks with structured chapter-by-chapter rubric review.

## Required Authoritative Inputs

- **Thesis DOCX:** `2025003022柳航-基于Spring Boot与Vue的非遗文化传承与互动平台设计与实现-论文初稿.docx` (or user-specified revision).
- **School Guidance Rubric:** Distilled in [references/school-rubric.md](references/school-rubric.md) from the university's 5 official guides.
- **Project Ground Truth:** Live repository (`backend/`, `frontend/`, `sql/00_schema.sql`, `backend/target/surefire-reports/`).

## Audit Procedure (Read-Only)

1. Run the deterministic final audit script:

```bash
python .agents/skills/thesis-final-audit/scripts/audit_thesis_docx.py --project . --docx "<path-to-thesis.docx>"
```

2. Cross-check technical claims using `ich-project-analysis`, database 1-to-1 parity using `database-er-design`, figure/margin diagnostics using `se-diagram-design` / `paper-figures-tables`, and scholarly review / policy standards using `paper-review` + `paper-policy` + `documents`.
3. Report results strictly separated into:
   - **Deterministic PASS / FAIL checks** (abstract length & 3-paragraph count, Ch2 <10% ratio, section margins & pagination, 1-to-1 DB column parity, sequential clickable citations 1..N, zero hallucinated tech claims, figure/table cross-refs, three-line table borders).
   - **Semantic / Manual Review Items** (items that require human sign-off in WPS Office / Microsoft Word, such as refreshing the TOC field via Ctrl+A → F9, verifying visual pagination & multi-page continuation table titles `（续）`, and confirming cover-page crest bitmap placement).

## Strict Boundaries

- **Read-only audit:** Never mutate the thesis `.docx`, figures, or business source code while running `thesis-final-audit`.
- **No fabricated PASS:** If headless Word/LibreOffice PDF page rendering is unavailable on the host, explicitly report visual page-break verification as pending manual WPS/Word inspection rather than claiming full visual pagination PASS.
