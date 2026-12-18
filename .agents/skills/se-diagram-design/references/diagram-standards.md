# Software Engineering Diagram Standards (Yuxi Normal University Thesis)

- **Print-Safe Styling:** Clean monochrome / dark-ink (`#111827`) stroke linework on pure `#FFFFFF` canvas (optional ultra-light `#F8FAFC` header/root fills) so figures remain equally legible in black-and-white print and digital PDF.
- **Typography:** `'Microsoft YaHei', 'SimHei', 'SimSun', 'Times New Roman', sans-serif`; no font smaller than 10px at 1x SVG scale (rendered at 3x = ~300 DPI).
- **No Baked Titles:** Never draw `图X-X 标题` inside the SVG/PNG; always place captions in native Word `图标题` paragraphs directly below the inline image.
- **Printable Width Cap:** A4 (21.00 cm) with 3.18 cm left/right margins gives 14.64 cm text width; clamp embedded images to `<= 14.40 cm` (`5.67 in`).
- **Resolution Floor:** Minimum 200 DPI required by school rules; target >= 300 DPI effective resolution at placed width.
- **Anti-Patterns Rejected:**
  - Mixing DFD + Use-Case diagrams in Chapter 3 functional modeling.
  - Multi-function "admin mega-flowcharts" listing 10+ unrelated admin modules side-by-side.
  - Arrows crossing text labels without white pill backgrounds or clean routing.
  - Unimplemented technologies (Spring AI, MinIO, Elasticsearch, vector DB) inside architecture diagrams.
