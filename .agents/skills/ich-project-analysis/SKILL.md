---
name: ich-project-analysis
description: Extract verified technical facts, modules, RESTful APIs, business flows, security rules, AI Q&A routing logic, and test evidence directly from the Spring Boot 3 + Vue 3 ICH platform source code. Use whenever writing, updating, or auditing thesis claims about system architecture, features, code excerpts, or test metrics for the ICH platform. Do not modify business source code when running this skill.
---

# ICH Project Analysis

Ground every technical claim in the graduation thesis ("基于 Spring Boot 与 Vue 的非遗文化传承与互动平台设计与实现") directly in the real repository at `D:\新建文件夹\毕业设计`. Never invent unimplemented frameworks, middleware, frontend pages, or test counts.

## Core Workflow

1. Run the deterministic read-only extractor first to collect an up-to-date snapshot of versions, controllers, frontend routes, AI routing constants, and Surefire test results:

```bash
python .agents/skills/ich-project-analysis/scripts/analyze_ich_project.py --project . --format markdown
```

2. When drafting or verifying specific chapters, inspect the exact source files referenced by the extractor output rather than relying on memory or older design documents (older docs may mention retired plans).
3. Before writing or approving any technical statement, cross-check [references/fact-boundaries.md](references/fact-boundaries.md) to avoid known hallucination traps.

## Evidence Rules

- **Strict read-only scope:** Never edit `backend/`, `frontend/`, or `sql/` files while performing thesis analysis.
- **Exact versions only:** Report versions directly from `backend/pom.xml` and `frontend/package.json`.
- **Honest feature boundaries:** Clearly distinguish implemented backend capabilities from frontend UI pages (for example, certified inheritor self-management endpoints exist in backend controllers with ownership checks, while frontend currently exposes `/inheritor-apply` and `/profile` without a standalone inheritor workbench view).
- **Non-screenshot code excerpts:** Extract concise verbatim segments directly from `backend/src/main/java/com/yuxi/ich/...` and `frontend/src/...` with accurate line-by-line Chinese annotations.
- **Verified test counts:** Report only real counts parsed from `backend/target/surefire-reports/TEST-*.xml` (excluding temporary debug classes such as `TmpMapperDebugTests`) and recorded acceptance reports in `docs/`.

## Handoffs

- Database DDL, E-R derivation, and 1-to-1 table audits belong to `database-er-design`.
- Prose drafting belongs to `paper-writing`; diagram creation belongs to `paper-figures-tables` and `se-diagram-design`.
- Full thesis rubric verification belongs to `thesis-final-audit`.
