# AI-Powered Gmail Analyzer & Phishing Detection Setup

This project integrates **official Google OAuth 2.0**, the **Gmail REST API v1**, **Gmail History API incremental sync**, **SPF/DKIM/DMARC/DNS forensic phishing detection**, an **isolated sandboxed HTML email reader**, and an **AI Email Assistant** via Vercel Serverless Functions (`api/`).

## 1. Google Cloud Console Configuration

1. Open [Google Cloud Console](https://console.cloud.google.com/) and create/select a project.
2. **Enable the Gmail API** (`APIs & Services → Library → Gmail API`).
3. Configure the **OAuth consent screen** (`External` or `Internal`) and add your test Gmail account(s) while in Testing mode.
4. Add the following scopes:
   - `openid`
   - `email`
   - `profile`
   - `https://www.googleapis.com/auth/gmail.readonly`
   - `https://www.googleapis.com/auth/gmail.modify`
   - `https://www.googleapis.com/auth/gmail.send`
5. Go to **Credentials → Create Credentials → OAuth client ID → Web application**.
6. Add **Authorized redirect URIs**:
   - Production: `https://<your-vercel-domain>/api/auth/callback`
   - Local (`vercel dev`): `http://localhost:3000/api/auth/callback`

## 2. Required Environment Variables

Set these in **Vercel → Project Settings → Environment Variables** (or local `.env` when running `vercel dev`):

| Variable | Required | Purpose |
| --- | --- | --- |
| `GOOGLE_CLIENT_ID` | Yes | OAuth 2.0 Client ID from Google Cloud Console |
| `GOOGLE_CLIENT_SECRET` | Yes | OAuth 2.0 Client Secret (**server-side only**) |
| `TOKEN_ENCRYPTION_KEY` | Yes | 32+ character secret used for AES-256-GCM token encryption |
| `GEMINI_API_KEY` | Optional | Enables server-side Gemini 2.0 Flash email analysis & assistant |
| `GMAIL_PUBSUB_TOPIC` | Optional | Enables `/api/gmail/watch` push notifications via Pub/Sub |

> Never expose `GOOGLE_CLIENT_SECRET`, `TOKEN_ENCRYPTION_KEY`, `GEMINI_API_KEY`, or OAuth tokens in frontend code.

## 3. Architecture Summary

- `api/_lib/security.js` — AES-256-GCM token encryption, `HttpOnly; SameSite=Lax; Secure` cookies, CSRF `state` verification, automatic OAuth refresh, rate limiting, and privacy-safe audit logging.
- `api/_lib/analyzer.js` — Forensic SPF/DKIM/DMARC + DNS MX/SPF/DMARC + Reply-To mismatch + impersonation + lookalike domain + suspicious URL + dangerous attachment analyzer, plus 13-category classification and optional Gemini API enhancement.
- `api/_lib/gmail.js` — Gmail REST API client with retry/backoff, recursive MIME parser, HTML sanitizer, and RFC 2822 reply builder.
- `api/auth/*` — `google.js`, `callback.js`, `status.js`, `disconnect.js` (revokes token via Google).
- `api/gmail/*` — `messages.js` (paginated + History API incremental sync), `action.js` (read/star/important/archive/spam/trash), `assistant.js` (summarize/threat/deadlines/payments/suggested reply), `reply.js` (explicit-approval-only send), `watch.js` (Pub/Sub watch).
- `public/gmail-ui.js` — Gmail-inspired dashboard, 13-category sidebar, threat score bars, expandable header details, **zero-JS sandboxed `<iframe sandbox="">` HTML reader**, suspicious link confirmation modal, and AI Email Assistant.
