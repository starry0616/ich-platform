# Yuxi Normal University CS Graduation Thesis Acceptance Rubric

Distilled from:
1. 《计算机科学与技术专业毕业论文写作要求》
2. 《计算机科学与技术专业毕业论文（设计）格式模板》
3. 《论文写作1-章节结构和写作建议》
4. 《论文写作2-关键章节参考》
5. 《论文写作2-分析设计实现参考》

## Chapter-by-Chapter Gates

- **Cover & Declarations:** A4, 2.50 cm all margins, no header/footer; accurate student metadata (柳航 / 2025003022 / 工学院 / 计算机科学与技术 / 李春萍 讲师).
- **Abstract (CN & EN):** Standard 3-paragraph layout (Background/Pain points → Design/Stack/Core mechanisms → Thesis scope/Verification); CN total 300–500 chars; 3–5 keywords; Roman page numbers (I, II, III through TOC).
- **Ch1 绪论:** 1.1 covers domain, traditional→modern shift, and 1–2 flaws of existing systems; 1.2 reviews domestic & international literature with substantive critique; 1.3 addresses 1.1 flaws with concrete improvements and study scope.
- **Ch2 相关技术介绍:** Concise and project-bound; prose share strictly `< 10%` of Ch1–Ch7 body.
- **Ch3 系统需求分析:** 3.1 business context; 3.2 uses **one** primary modeling tool (either role-refined UML Use Cases with `<<include>>` OR layered DFD, not redundant mixing); non-functional & feasibility analysis included.
- **Ch4 系统设计:** 3-tier functional module tree; one unit flowchart per core function with single `开始` entry and single `结束` exit (no flat multi-module admin mega-flowchart); strict 4-step DB design (`初始实体 -> E-R与关系对推导 -> 最终实体集与实体属性图 -> 5列物理表结构`) matching `sql/00_schema.sql` 1-to-1.
- **Ch5 系统实现:** Must open with environment/tool configuration & rationale (`5.1 配置选择与完成`); each core module combines UI implementation screenshots with non-screenshot formatted front-end + back-end annotated code excerpts.
- **Ch6 系统测试:** Explains test methodologies selected; uses concrete test input values (real accounts, invalid inputs, queries); MUST include real error/failure test cases with root-cause analysis and fixes, followed by full regression verification.
- **Ch7 总结与展望:** Summarizes module completion vs. goals and proposes 2–3 concrete technical/functional future directions.
- **References & Citations:** GB/T 7714—2015, >= 15 authoritative recent (5-year) works, 3+ authors use `等`/`et al.`, strictly sequential first-appearance numbering `[1]..[N]`, zero uncited entries, clickable jump links/endnotes.
- **Formatting & Tables/Figures:** Margins 2.54 cm top/bottom, 3.18 cm left/right from Abstract onward; chapter headers with bottom rule; continuous Arabic pagination starting at 1 in Ch1; three-line tables (top/bottom 1.5pt, header bottom 0.5–0.75pt, no vertical lines); captions 黑体五号 (figures below, tables above); body 小四宋体 + Times New Roman, 2-char first-line indent, 1.25x line spacing.
