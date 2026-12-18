---
name: database-er-design
description: Parse real MySQL/H2 SQL DDL scripts in the ICH platform to extract tables, columns, primary/foreign keys, and relationships; enforce strict 1-to-1 correspondence across E-R diagrams, entity-attribute diagrams, and physical table tables; and export editable Mermaid/SVG E-R artifacts. Use for Chapter 4 database modeling, E-R diagram creation or verification, and SQL schema drift audits.
---

# Database E-R Design

Extract database structure directly from `sql/00_schema.sql` (and verify parity with `backend/src/main/resources/db/schema-h2.sql`) so every conceptual entity, relationship, attribute ellipse, and physical table in the thesis is 100% grounded in real DDL.

## Core Workflow

1. Run the deterministic SQL & E-R inspector before designing or editing database sections or figures:

```bash
python .agents/skills/database-er-design/scripts/inspect_sql_er.py --project . --check-h2
```

2. To verify that a thesis DOCX's physical tables (e.g. `表4-1`..`表4-11`) strictly match `sql/00_schema.sql` column-by-column:

```bash
python .agents/skills/database-er-design/scripts/inspect_sql_er.py --project . --docx "<path-to-thesis.docx>"
```

3. To generate an editable Mermaid E-R specification (or JSON schema for custom Chen SVG generation):

```bash
python .agents/skills/database-er-design/scripts/inspect_sql_er.py --project . --emit-mermaid
```

4. Consult [references/er-rules.md](references/er-rules.md) for the required 4-step university thesis database derivation workflow (`初始实体分析 -> E-R图与关系对分析 -> 最终实体集与实体属性图 -> 5列物理表结构`).

## Non-Negotiable Invariants

- **Never reverse-engineer E-R from ad-hoc guesses:** Derive final entities and foreign keys explicitly from conceptual relationships (1:1, 1:n, m:n).
- **Strict 1-to-1 parity:** Every core entity in the overall E-R diagram appears once; every final entity has a matching entity-attribute diagram (primary key underlined) and physical table with the exact same attribute/column set as `sql/00_schema.sql`.
- **M:N decomposition:** The many-to-many `非遗项目 — 传承(m:n) — 非遗传承人` relationship explicitly derives the associative entity `项目传承关联 (ich_project_inheritor)`.
- **Dual-schema parity:** Flag any table/column drift between MySQL `sql/00_schema.sql` and H2 `backend/src/main/resources/db/schema-h2.sql`.
- **Read-only on SQL:** Never alter SQL migration or schema files during thesis verification.
