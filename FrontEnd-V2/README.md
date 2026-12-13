# BlueMoon Apartment

Vietnamese administration and resident portals built on [Shadcn Admin](https://github.com/satnaing/shadcn-admin).

## Local development

Use Node.js 22.12+ and the pnpm version in [package.json](package.json). Start the existing Spring Boot backend and its configured MySQL before opening the app.

```sh
cd FrontEnd-V2
pnpm install --frozen-lockfile
pnpm dev
```

Open <http://localhost:3001>. The Vite server proxies `/api` to the backend on port 9090. To target a different backend, copy [.env.example](.env.example) to `.env.local` and set `BLUEMOON_API_TARGET`. Keep `VITE_API_ORIGIN` empty for same-origin requests. Sign in with an account from the configured backend.

## Build and test

```sh
pnpm exec tsc -b
pnpm lint
pnpm build
pnpm exec playwright install chromium
pnpm test
pnpm preview
```

Set `BLUEMOON_CHROME_PATH` to an installed Chromium or Chrome executable to run browser tests with that browser. The production build is in `dist/`. Configure the deployment to serve `index.html` for frontend routes and forward same-origin `/api/*` requests to the backend. Vite's proxy configuration is used by development and preview.

## QR demo

Follow the repository's [QR demo environment guide](../docs/testing/qr-demo-payment.md) for the dedicated local database and backend profile. Set `PAYMENT_DEMO_FRONTEND_ORIGIN=http://localhost:3001` when both steps run on the same computer. For phone testing, start `pnpm dev --host 0.0.0.0`, use the computer's LAN address with port 3001 in the backend origin, and open that origin on both devices. The phone uses its own authenticated resident session. Keep VietQR and real bank configuration disabled in the QR demo profile.

The [redesign report](docs/redesign-report.md) lists feature coverage, verification and screenshots. The original [Shadcn Admin MIT license](LICENSE), [Horizon UI license](docs/Horizon-UI-LICENSE), and [font license](public/fonts/OFL.txt) are included.
