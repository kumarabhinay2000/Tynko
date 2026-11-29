# 05 — Configuration, Tooling & Build Pipeline

## 1. Dependencies ([`package.json`](../package.json))

| Category | Packages & Versions |
|---|---|
| Runtime UI | `react` (`^19.3.1`), `react-dom` (`^19.3.1`) |
| Client QR Generation | `qrcode` (`^1.5.4`), `@types/qrcode` (`^1.5.6`) |
| Build & Dev | `vite` (`^8.4.0`), `@vitejs/plugin-react` (`^6.3.0`), `typescript` (`~7.0.2`) |
| Linting | `oxlint` (`^1.94.0`) |
| Testing | `vitest` (`^5.1.2`), `jsdom` (`^31.0.1`), `@testing-library/react` (`^16.3.3`) |
| Type Definitions | `@types/react` (`^19.3.0`), `@types/react-dom` (`^19.3.0`), `@types/node` (`^26.6.6`) |

---

## 2. TypeScript Strictness ([`tsconfig.json`](../tsconfig.json), [`tsconfig.app.json`](../tsconfig.app.json), [`tsconfig.node.json`](../tsconfig.node.json))

- Project-reference build executed via `tsc -b` prior to `vite build`.
- `tsconfig.app.json` enforces:
  - `target: es2023`, `module: esnext`, `moduleResolution: bundler`, `jsx: react-jsx`
  - `verbatimModuleSyntax: true` (type-only imports must use `import type`)
  - `erasableSyntaxOnly: true` (forbids TypeScript enum/parameter-property runtime emit syntax)
  - `noUnusedLocals: true`, `noUnusedParameters: true`, `noFallthroughCasesInSwitch: true`
  - `allowArbitraryExtensions: true` (supports binary asset imports such as `.jpg`)

---

## 3. Linter & Test Configurations

- **[`.oxlintrc.json`](../.oxlintrc.json):** Enables `react`, `typescript`, and `oxc` plugins with `react/rules-of-hooks: "error"` and `react/only-export-components: "warn"`.
- **[`vitest.config.ts`](../vitest.config.ts):** Runs unit and DOM component tests in isolated `jsdom` environment with `clearMocks: true`.
- **[`vite.config.ts`](../vite.config.ts):** Dev server listens on port `5173` and proxies `/api`, `/actuator`, `/swagger-ui`, and `/v3` to `http://localhost:8080`.
