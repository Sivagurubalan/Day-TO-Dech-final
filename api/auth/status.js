import {
  getValidSession,
  isGoogleOAuthConfigured,
  sendJson,
} from "../_lib/security.js";

export default async function handler(req, res) {
  const configured = isGoogleOAuthConfigured();
  const aiEnabled = Boolean(process.env.GEMINI_API_KEY);
  const pubsubConfigured = Boolean(process.env.GMAIL_PUBSUB_TOPIC);

  if (!configured) {
    return sendJson(res, 200, {
      configured: false,
      connected: false,
      aiEnabled,
      pubsubConfigured,
      requiredEnvVars: ["GOOGLE_CLIENT_ID", "GOOGLE_CLIENT_SECRET", "TOKEN_ENCRYPTION_KEY"],
    });
  }

  const session = await getValidSession(req, res);
  if (!session) {
    return sendJson(res, 200, {
      configured: true,
      connected: false,
      aiEnabled,
      pubsubConfigured,
    });
  }

  // Never expose accessToken or refreshToken to the frontend!
  return sendJson(res, 200, {
    configured: true,
    connected: true,
    aiEnabled,
    pubsubConfigured,
    profile: {
      email: session.email,
      name: session.name,
      picture: session.picture,
      connectedAt: session.connectedAt,
    },
  });
}
