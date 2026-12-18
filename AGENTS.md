# 毕业论文与工程制图 Skills 协作规范

本项目为本科毕业设计及论文工程：《基于 Spring Boot 与 Vue 的非遗文化传承与互动平台设计与实现》。

## 强制 Skills 调用映射（修改或审查论文时必须遵循）

| 任务类型 | 必须调用的 Skill | 协同 Skill |
|---|---|---|
| 论文正文撰写与修改 | `$paper-writing` | `$ich-project-analysis`、`$documents` |
| 论文结构与学术质量审查 | `$paper-review` | `$thesis-final-audit` |
| 图表绘制与视觉质检 | `$paper-figures-tables` | `$se-diagram-design` |
| 学校规范与格式合规检查 | `$paper-policy` | `$documents` |
| 技术事实、源码与测试数据核验 | `$ich-project-analysis` | — |
| 数据库 SQL 分析与 E-R 图核验 | `$database-er-design` | `$paper-figures-tables` |
| 论文逐章审查与最终验收 | `$thesis-final-audit` | `$paper-review`、`$paper-policy` |

## 项目安全边界

1. 撰写或修改论文期间，不得修改 `backend/`、`frontend/`、`sql/` 中的业务代码与建表脚本。
2. 不得删除现有论文文档与 `论文配图/` 目录中的成品图件。
3. 未经用户明确指令，不得执行 `git commit` 或 `git push`。
4. 论文中所有版本号、接口路径、表结构、算法公式与测试数据必须通过对应 Skills 从真实仓库核验，严禁虚构未实现技术栈。
