import {
  auditLog,
  getRedirectUri,
  isGoogleOAuthConfigured,
  readAndClearStateCookie,
  safeEqual,
  saveSession,
} from "../_lib/security.js";

function redirectInbox(res, query = "") {
  res.statusCode = 302;
  res.setHeader("Location", `/?section=inbox${query ? "&" + query : ""}`);
  res.end();
}

export default async function handler(req, res) {
  if (!isGoogleOAuthConfigured()) {
    return redirectInbox(res, "oauth_error=not_configured");
  }

  const url = new URL(req.url, `http://${req.headers.host || "localhost"}`);
  const code = url.searchParams.get("code") || "";
  const state = url.searchParams.get("state") || "";
  const oauthErr = url.searchParams.get("error") || "";
  const expectedState = readAndClearStateCookie(res, req);

  if (oauthErr) {
    auditLog("oauth_denied", "anonymous", { error: oauthErr });
    return redirectInbox(res, `oauth_error=${encodeURIComponent(oauthErr)}`);
  }
  if (!code || !state || !expectedState || !safeEqual(state, expectedState)) {
    auditLog("oauth_state_mismatch", "anonymous");
    return redirectInbox(res, "oauth_error=invalid_state");
  }

  try {
    const tokenRes = await fetch("https://oauth2.googleapis.com/token", {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: new URLSearchParams({
        code,
        client_id: process.env.GOOGLE_CLIENT_ID,
        client_secret: process.env.GOOGLE_CLIENT_SECRET,
        redirect_uri: getRedirectUri(req),
        grant_type: "authorization_code",
      }),
    });

    if (!tokenRes.ok) {
      auditLog("oauth_token_exchange_failed", "anonymous", { status: tokenRes.status });
      return redirectInbox(res, "oauth_error=token_exchange_failed");
    }

    const tokens = await tokenRes.json();
    const profileRes = await fetch("https://www.googleapis.com/oauth2/v2/userinfo", {
      headers: { Authorization: `Bearer ${tokens.access_token}` },
    });
    const profile = profileRes.ok ? await profileRes.json() : {};

    if (!profile.email) {
      return redirectInbox(res, "oauth_error=missing_profile");
    }

    saveSession(res, req, {
      email: profile.email,
      name: profile.name || profile.email.split("@")[0],
      picture: profile.picture || "",
      accessToken: tokens.access_token,
      refreshToken: tokens.refresh_token || "",
      expiresAt: Date.now() + Number(tokens.expires_in || 3600) * 1000,
      connectedAt: Date.now(),
    });

    auditLog("oauth_connected", profile.email);
    return redirectInbox(res, "gmail_connected=1");
  } catch (err) {
    auditLog("oauth_callback_exception", "anonymous", { message: err?.message });
    return redirectInbox(res, "oauth_error=server_error");
  }
}
