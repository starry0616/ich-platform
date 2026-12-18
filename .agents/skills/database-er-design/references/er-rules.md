# University Thesis Database & E-R Standards

## 4-Step Logical Derivation (Required by School Guides)

1. **初始实体分析 (Initial Entities):** List the 10 initial core entities with their intrinsic attributes and primary keys before relationship-derived foreign keys are added.
2. **实体间关系分析与总体 E-R 图 (Overall Chen E-R + Pairwise Analysis):**
   - Draw the overall Chen E-R diagram: rectangles = entities (each appearing exactly once), diamonds = relationships, orthogonal lines, explicit `1`/`n`/`m` cardinalities.
   - Analyze every relationship pair explicitly:
     - `1:n` → add the "1"-side primary key as a foreign key on the "n"-side entity.
     - `1:1` → add the foreign key (`user_id`) onto `ich_inheritor`.
     - `m:n` (`非遗项目 — 传承 — 非遗传承人`) → create associative entity `项目传承关联 (ich_project_inheritor)`.
3. **最终实体集与实体属性图 (Final 11 Entities + Attribute Diagrams):**
   - List all 11 final entities after FK additions and associative entity creation.
   - Draw clean single-perimeter Chen attribute diagrams (underlined PK, dashed FK, zero line occlusion) covering all 11 final entities.
4. **物理结构设计 (5-Column Three-Line Tables):**
   - Use exact headers: `字段名称 | 字段类型 | 是否为空 | 字段长度 | 备注`.
   - Preface each table with one sentence naming its exact columns and auto-increment primary key.
   - Every listed column must match both its entity-attribute diagram and `sql/00_schema.sql` 1-to-1.

## Core 11 Final Entities (Out of 24 Total Tables in `dsh_ich`)

`sys_user` (15), `ich_category` (10), `ich_project` (24), `ich_inheritor` (19), `ich_project_inheritor` (5), `cms_article` (18), `ich_activity` (21), `act_signup` (15), `interaction` (11), `ai_knowledge` (12), `ai_chat` (17).
