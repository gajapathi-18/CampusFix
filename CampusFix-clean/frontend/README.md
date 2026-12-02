# CampusFix frontend

React 19 + Vite single-page app for CampusFix.

```bash
npm install
npm run dev      # http://localhost:5173, proxies /api to http://localhost:8080
npm run lint
npm run build
```

Set `VITE_API_BASE_URL` when the API is hosted on a different origin, and `VITE_DEV_API_PROXY` to point the dev proxy at a non-default backend. See the [root README](../README.md) for the full project.
