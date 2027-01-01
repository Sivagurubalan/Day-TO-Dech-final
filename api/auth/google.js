import {
  auditLog,
  checkRateLimit,
  createOAuthState,
  getRedirectUri,
  isGoogleOAuthConfigured,
  sendJson,
  setStateCookie,
} from "../_lib/security.js";

const SCOPES = [
  "openid",
  "email",
  "profile",
  "https://www.googleapis.com/auth/gmail.readonly",
  "https://www.googleapis.com/auth/gmail.modify",
  "https://www.googleapis.com/auth/gmail.send",
].join(" ");

export default function handler(req, res) {
  if (!checkRateLimit(req, "oauth_start", 20, 60_000)) {
    return sendJson(res, 429, { error: "Too many authentication requests. Please wait a minute." });
  }
  if (!isGoogleOAuthConfigured()) {
    return sendJson(res, 503, {
      error: "Google OAuth is not configured on the backend.",
      requiredEnvVars: ["GOOGLE_CLIENT_ID", "GOOGLE_CLIENT_SECRET", "TOKEN_ENCRYPTION_KEY"],
      guide: "Set these environment variables in Vercel Project Settings and register your callback URL in Google Cloud Console.",
    });
  }

  const state = createOAuthState();
  setStateCookie(res, req, state);
  const redirectUri = getRedirectUri(req);

  const authUrl = new URL("https://accounts.google.com/o/oauth2/v2/auth");
  authUrl.searchParams.set("client_id", process.env.GOOGLE_CLIENT_ID);
  authUrl.searchParams.set("redirect_uri", redirectUri);
  authUrl.searchParams.set("response_type", "code");
  authUrl.searchParams.set("scope", SCOPES);
  authUrl.searchParams.set("access_type", "offline");
  authUrl.searchParams.set("prompt", "consent");
  authUrl.searchParams.set("include_granted_scopes", "true");
  authUrl.searchParams.set("state", state);

  auditLog("oauth_start", "anonymous", { redirectUri });
  res.statusCode = 302;
  res.setHeader("Location", authUrl.toString());
  res.end();
}
