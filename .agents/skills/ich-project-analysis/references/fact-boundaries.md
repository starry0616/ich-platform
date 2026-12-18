# Verified Fact Boundaries (ICH Platform)

Check every thesis statement against these verified architectural boundaries before approving prose or figures.

## Implemented vs. Not Implemented

| Area | Verified Actual Implementation | Common Hallucination to Reject |
|---|---|---|
| Backend Stack | Java 17, Spring Boot 3.2.5, Spring Security, JJWT 0.12.5, MyBatis-Plus 3.5.7, MySQL 8.0 + H2 dual profile | Spring Cloud microservices, Spring Boot 2.x, JPA/Hibernate |
| Frontend Stack | Vue 3.4.27, Vite 5.2.11, Element Plus 2.7.5, Pinia 2.1.7, Vue Router 4.3.2, Axios 1.7.2; pure CSS bar charts in admin dashboard | Vue 2, Vuex, Webpack, ECharts/AntV chart library |
| Media Storage | Local disk under `uploads/yyyyMMdd/{uuid}.{ext}` served via `/uploads/**` and `/api/media/file/**`, validated with extension whitelist + `ImageIO` decoding + DB failure cleanup | Active MinIO / Alibaba OSS / CDN integration (valid only as future work in Ch7) |
| AI Q&A Engine | Two-tier SQL tables (`ai_knowledge` + `ai_knowledge_chunk`), four-domain routing (`PLATFORM`, `SMALLTALK`, `KB_FACTUAL`, `KB_GENERAL`), weighted keyword + chunk recall (`3*title + 1*content + bonus`, normalized `/6.0`, `minScore=0.3`, `topK=3`), JDK `HttpClient` OpenAI-compatible caller (GLM-4-Flash / SiliconFlow), four modes (`MODEL`, `TEMPLATE`, `MODEL_GENERAL`, `NONE`), API Key kept in runtime memory only | Spring AI framework, vector database (Milvus/Chroma/Elastic kNN), fine-tuned LLM, AES-GCM key persisted in DB (deprecated columns retained only for schema compatibility) |
| Concurrency & Idempotency | Activity signup uses `ich_activity.version` optimistic lock (`tryOccupyQuota`, `MAX_RETRY=3`) + reuses cancelled `act_signup` row; favorite/like uses query-before-write toggle in `InteractionService` + SQL atomic counter updates | Redis distributed lock / RabbitMQ async queue (valid only as future work) |
| Security | BCrypt password hashing, dual JWT (`accessToken` 120m / `refreshToken` 7d), `TokenBlacklist`, real-time `SysUser.status` check in `JwtAuthenticationFilter`, `LoginRateLimiter` (account 5/5m lock 15m, IP 20/15m), ID card desensitization, ownership checks | RSA frontend-backend encryption, OAuth2/SSO |
| Inheritor Role | Backend endpoints implemented with ownership checks; frontend provides `/inheritor-apply` and `/profile` | Claiming a standalone frontend inheritor workbench page already exists |
