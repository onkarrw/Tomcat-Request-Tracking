/**
 * Minimal single-file OAuth2-style Auth Server
 * -----------------------------------------------
 * Endpoints:
 *   GET  /authorize   - shows login UI, redirects back with ?code=...&state=...
 *   POST /token       - exchanges code (or refresh_token) for an access_token
 *   GET  /userinfo    - returns user profile for a valid Bearer access_token
 *
 * Hardcoded credentials: username = admin, password = Passw0rd
 *
 * Run:  node auth-server.js
 * Listens on: http://localhost:6789
 *
 * No external dependencies - uses only Node.js built-in modules.
 */

'use strict';

const http = require('http');
const crypto = require('crypto');
const { URL } = require('url');

const PORT = 6789;
const VALID_USERNAME = 'admin';
const VALID_PASSWORD = 'Passw0rd';
const CLIENT_ID = 'demo-client';
const CLIENT_SECRET = 'demo-secret';

const CODE_TTL_MS = 60 * 1000;          // authorization codes expire in 60s
const ACCESS_TOKEN_TTL_MS = 60 * 60 * 1000; // access tokens expire in 1h

// ---- In-memory stores (fine for a mock/dev server) ----
const authCodes = new Map();   // code -> { clientId, redirectUri, scope, state, username, expiresAt }
const accessTokens = new Map(); // token -> { username, scope, expiresAt }

function randomToken(bytes = 24) {
  return crypto.randomBytes(bytes).toString('hex');
}

function sendJson(res, statusCode, obj) {
  const body = JSON.stringify(obj, null, 2);
  res.writeHead(statusCode, {
    'Content-Type': 'application/json; charset=utf-8',
    'Content-Length': Buffer.byteLength(body),
    'Cache-Control': 'no-store',
    'Access-Control-Allow-Origin': '*',
  });
  res.end(body);
}

function sendHtml(res, statusCode, html) {
  res.writeHead(statusCode, {
    'Content-Type': 'text/html; charset=utf-8',
    'Content-Length': Buffer.byteLength(html),
    'Cache-Control': 'no-store',
  });
  res.end(html);
}

function readBody(req) {
  return new Promise((resolve, reject) => {
    let data = '';
    req.on('data', (chunk) => {
      data += chunk;
      if (data.length > 1e6) {
        reject(new Error('Payload too large'));
        req.destroy();
      }
    });
    req.on('end', () => resolve(data));
    req.on('error', reject);
  });
}

async function parseBody(req) {
  const raw = await readBody(req);
  const contentType = req.headers['content-type'] || '';
  if (contentType.includes('application/json')) {
    try {
      return raw ? JSON.parse(raw) : {};
    } catch {
      return {};
    }
  }
  // default: application/x-www-form-urlencoded
  const params = new URLSearchParams(raw);
  const obj = {};
  for (const [k, v] of params.entries()) obj[k] = v;
  return obj;
}

function escapeHtml(str = '') {
  return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
}

// ---- Login page renderer ----
function renderLoginPage({ clientId, redirectUri, scope, state, responseType, error }) {
  return `<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<title>Sign in - Auth Server</title>
<style>
  * { box-sizing: border-box; }
  body {
    margin: 0;
    min-height: 100vh;
    display: flex;
    align-items: center;
    justify-content: center;
    font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;
    background: radial-gradient(circle at top left, #5b6bf5 0%, #7d3cf0 45%, #2b1055 100%);
  }
  .card {
    width: 380px;
    max-width: 92vw;
    background: rgba(255, 255, 255, 0.98);
    border-radius: 16px;
    padding: 36px 32px 28px;
    box-shadow: 0 20px 60px rgba(0, 0, 0, 0.35);
    animation: pop .35s ease-out;
  }
  @keyframes pop {
    from { transform: translateY(8px) scale(.98); opacity: 0; }
    to   { transform: translateY(0) scale(1); opacity: 1; }
  }
  .logo {
    width: 46px; height: 46px;
    border-radius: 12px;
    background: linear-gradient(135deg, #6a5cff, #b16cff);
    display: flex; align-items: center; justify-content: center;
    color: #fff; font-weight: 700; font-size: 20px;
    margin: 0 auto 18px;
  }
  h1 {
    font-size: 19px;
    text-align: center;
    color: #1a1a2e;
    margin: 0 0 4px;
  }
  p.sub {
    text-align: center;
    color: #6b6b80;
    font-size: 13px;
    margin: 0 0 22px;
    word-break: break-all;
  }
  label {
    display: block;
    font-size: 12px;
    font-weight: 600;
    color: #33334d;
    margin-bottom: 6px;
    margin-top: 16px;
  }
  input[type="text"], input[type="password"] {
    width: 100%;
    padding: 11px 12px;
    border-radius: 9px;
    border: 1.5px solid #e2e2ec;
    font-size: 14px;
    outline: none;
    transition: border-color .15s, box-shadow .15s;
    background: #fafafd;
  }
  input:focus {
    border-color: #7d5cff;
    box-shadow: 0 0 0 3px rgba(125, 92, 255, 0.15);
    background: #fff;
  }
  button {
    width: 100%;
    margin-top: 22px;
    padding: 12px;
    border: none;
    border-radius: 9px;
    background: linear-gradient(135deg, #6a5cff, #9b5cff);
    color: #fff;
    font-size: 14px;
    font-weight: 600;
    cursor: pointer;
    transition: opacity .15s, transform .1s;
  }
  button:hover { opacity: 0.92; }
  button:active { transform: translateY(1px); }
  .error {
    margin-top: 16px;
    padding: 10px 12px;
    background: #fff1f1;
    border: 1px solid #ffd0d0;
    color: #b3261e;
    border-radius: 8px;
    font-size: 13px;
    text-align: center;
  }
  .hint {
    margin-top: 20px;
    text-align: center;
    font-size: 12px;
    color: #9a9ab0;
  }
  .hint code {
    background: #f1f0ff;
    color: #5b4bcf;
    padding: 2px 6px;
    border-radius: 5px;
    font-size: 12px;
  }
</style>
</head>
<body>
  <div class="card">
    <div class="logo">A</div>
    <h1>Sign in to continue</h1>
    <p class="sub">${escapeHtml(clientId || 'unknown-client')} wants access to your account</p>

    ${error ? `<div class="error">${escapeHtml(error)}</div>` : ''}

    <form method="POST" action="/authorize">
      <input type="hidden" name="client_id" value="${escapeHtml(clientId || '')}" />
      <input type="hidden" name="scope" value="${escapeHtml(scope || '')}" />
      <input type="hidden" name="state" value="${escapeHtml(state || '')}" />
      <input type="hidden" name="response_type" value="${escapeHtml(responseType || 'code')}" />

      <label for="redirect_uri">Redirect URL</label>
      <input type="text" id="redirect_uri" name="redirect_uri" value="${escapeHtml(redirectUri || '')}" placeholder="https://example.com/callback" required />

      <label for="username">Username</label>
      <input type="text" id="username" name="username" placeholder="admin" autocomplete="username" required />

      <label for="password">Password</label>
      <input type="password" id="password" name="password" placeholder="••••••••" autocomplete="current-password" required />

      <button type="submit">Sign in</button>
    </form>

    <div class="hint">Demo credentials: <code>admin</code> / <code>Passw0rd</code><br/>client_id: <code>${CLIENT_ID}</code></div>
  </div>
</body>
</html>`;
}

function renderInfoPage() {
  return `<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<title>Mock Auth Server</title>
<style>
  body { font-family: -apple-system, Segoe UI, Roboto, sans-serif; background:#0f0f1a; color:#eaeaf5; margin:0; padding:60px 20px; }
  .wrap { max-width: 640px; margin: 0 auto; }
  h1 { font-size: 24px; }
  code, .path { background:#1e1e2f; color:#a99bff; padding:2px 8px; border-radius:6px; }
  .ep { margin: 18px 0; padding: 16px 18px; background:#171725; border-radius:10px; border:1px solid #2a2a40; }
  .method { display:inline-block; font-size:11px; font-weight:700; padding:2px 8px; border-radius:5px; margin-right:8px; }
  .get { background:#1f4d3d; color:#7fe3b4; }
  .post { background:#4d3d1f; color:#e3c47f; }
</style>
</head>
<body>
<div class="wrap">
  <h1>🔐 Mock Auth Server</h1>
  <p>Running on port <code>6789</code>. Credentials: <code>admin</code> / <code>Passw0rd</code></p>

  <p>client_id: <code>${CLIENT_ID}</code> &nbsp; client_secret: <code>${CLIENT_SECRET}</code></p>

  <div class="ep"><span class="method get">GET</span><span class="path">/authorize?response_type=code&client_id=${CLIENT_ID}&redirect_uri=...&scope=openid&state=xyz</span></div>
  <div class="ep"><span class="method post">POST</span><span class="path">/token</span> — form or JSON body: grant_type=authorization_code&code=...&redirect_uri=...&client_id=${CLIENT_ID}&client_secret=${CLIENT_SECRET}</div>
  <div class="ep"><span class="method get">GET</span><span class="path">/userinfo</span> — header: Authorization: Bearer &lt;access_token&gt;</div>
</div>
</body>
</html>`;
}

function renderRedirectingPage(redirectUrl) {
  return `<!DOCTYPE html>
<html>
<head><meta charset="UTF-8"><title>Redirecting...</title>
<style>
  body { font-family: -apple-system, sans-serif; background:#0f0f1a; color:#eaeaf5; display:flex; align-items:center; justify-content:center; height:100vh; margin:0; }
  .box { text-align:center; }
  .spinner { width:34px; height:34px; border:3px solid #2a2a40; border-top-color:#7d5cff; border-radius:50%; animation:spin .8s linear infinite; margin:0 auto 16px; }
  @keyframes spin { to { transform: rotate(360deg); } }
  a { color:#a99bff; }
</style>
</head>
<body>
  <div class="box">
    <div class="spinner"></div>
    <p>Signed in. Redirecting...</p>
    <p><a href="${escapeHtml(redirectUrl)}">Click here if you are not redirected</a></p>
  </div>
  <script>window.location.replace(${JSON.stringify(redirectUrl)});</script>
</body>
</html>`;
}

// ---- Route handlers ----

function handleAuthorizeGet(req, res, query) {
  const { response_type, client_id, redirect_uri, scope, state } = query;

  if (response_type !== 'code') {
    return sendHtml(res, 400, renderLoginPage({
      clientId: client_id, redirectUri: redirect_uri, scope, state, responseType: response_type,
      error: `Unsupported response_type "${response_type}". Only "code" is supported.`,
    }));
  }
  if (!client_id) {
    return sendHtml(res, 400, renderLoginPage({
      clientId: client_id, redirectUri: redirect_uri, scope, state, responseType: response_type,
      error: 'Missing required parameter: client_id.',
    }));
  }
  if (client_id !== CLIENT_ID) {
    return sendHtml(res, 400, renderLoginPage({
      clientId: client_id, redirectUri: redirect_uri, scope, state, responseType: response_type,
      error: `Unknown client_id "${client_id}". Expected "${CLIENT_ID}".`,
    }));
  }

  return sendHtml(res, 200, renderLoginPage({
    clientId: client_id, redirectUri: redirect_uri, scope, state, responseType: response_type,
  }));
}

async function handleAuthorizePost(req, res) {
  const body = await parseBody(req);
  const { username, password, client_id, redirect_uri, scope, state, response_type } = body;

  const rerenderWithError = (msg, statusCode = 401) =>
      sendHtml(res, statusCode, renderLoginPage({
        clientId: client_id, redirectUri: redirect_uri, scope, state, responseType: response_type,
        error: msg,
      }));

  if (!redirect_uri) {
    return rerenderWithError('Missing redirect_uri.', 400);
  }

  let redirectUrlObj;
  try {
    redirectUrlObj = new URL(redirect_uri);
  } catch {
    return rerenderWithError('redirect_uri is not a valid URL.', 400);
  }

  if (client_id !== CLIENT_ID) {
    return rerenderWithError(`Unknown client_id "${client_id}". Expected "${CLIENT_ID}".`, 400);
  }

  if (username !== VALID_USERNAME || password !== VALID_PASSWORD) {
    return rerenderWithError('Invalid username or password. Try admin / Passw0rd.');
  }

  const code = randomToken(20);
  authCodes.set(code, {
    clientId: client_id,
    redirectUri: redirect_uri,
    scope: scope || '',
    state: state || '',
    username,
    expiresAt: Date.now() + CODE_TTL_MS,
  });

  redirectUrlObj.searchParams.set('code', code);
  if (state) redirectUrlObj.searchParams.set('state', state);

  return sendHtml(res, 200, renderRedirectingPage(redirectUrlObj.toString()));
}

function getClientCredentials(req, body) {
  // Support HTTP Basic auth (standard OAuth2 way) as well as body params.
  const authHeader = req.headers['authorization'] || '';
  const basicMatch = authHeader.match(/^Basic\s+(.+)$/i);
  if (basicMatch) {
    try {
      const decoded = Buffer.from(basicMatch[1], 'base64').toString('utf8');
      const idx = decoded.indexOf(':');
      if (idx !== -1) {
        return { client_id: decoded.slice(0, idx), client_secret: decoded.slice(idx + 1) };
      }
    } catch { /* ignore malformed header, fall through to body */ }
  }
  return { client_id: body.client_id, client_secret: body.client_secret };
}

async function handleToken(req, res) {
  const body = await parseBody(req);
  const { grant_type, code, redirect_uri } = body;
  const { client_id, client_secret } = getClientCredentials(req, body);

  if (grant_type !== 'authorization_code') {
    return sendJson(res, 400, {
      error: 'unsupported_grant_type',
      error_description: 'Only "authorization_code" grant_type is supported.',
    });
  }

  if (!code) {
    return sendJson(res, 400, { error: 'invalid_request', error_description: 'Missing code.' });
  }

  if (client_id !== CLIENT_ID || client_secret !== CLIENT_SECRET) {
    return sendJson(res, 401, {
      error: 'invalid_client',
      error_description: `Invalid client_id or client_secret. Expected client_id="${CLIENT_ID}".`,
    });
  }

  const record = authCodes.get(code);
  if (!record) {
    return sendJson(res, 400, { error: 'invalid_grant', error_description: 'Unknown or already-used code.' });
  }
  if (Date.now() > record.expiresAt) {
    authCodes.delete(code);
    return sendJson(res, 400, { error: 'invalid_grant', error_description: 'Authorization code has expired.' });
  }
  if (redirect_uri && record.redirectUri && redirect_uri !== record.redirectUri) {
    return sendJson(res, 400, { error: 'invalid_grant', error_description: 'redirect_uri mismatch.' });
  }
  if (client_id && record.clientId && client_id !== record.clientId) {
    return sendJson(res, 400, { error: 'invalid_grant', error_description: 'client_id mismatch.' });
  }

  // one-time use
  authCodes.delete(code);

  const accessToken = randomToken(32);
  const refreshToken = randomToken(32);
  accessTokens.set(accessToken, {
    username: record.username,
    scope: record.scope,
    expiresAt: Date.now() + ACCESS_TOKEN_TTL_MS,
  });

  return sendJson(res, 200, {
    access_token: accessToken,
    token_type: 'Bearer',
    expires_in: Math.floor(ACCESS_TOKEN_TTL_MS / 1000),
    refresh_token: refreshToken,
    scope: record.scope,
  });
}

function handleUserinfo(req, res) {
  const authHeader = req.headers['authorization'] || '';
  const match = authHeader.match(/^Bearer\s+(.+)$/i);

  if (!match) {
    res.setHeader('WWW-Authenticate', 'Bearer');
    return sendJson(res, 401, { error: 'invalid_token', error_description: 'Missing Bearer token.' });
  }

  const token = match[1];
  const record = accessTokens.get(token);

  if (!record) {
    res.setHeader('WWW-Authenticate', 'Bearer error="invalid_token"');
    return sendJson(res, 401, { error: 'invalid_token', error_description: 'Token is invalid.' });
  }
  if (Date.now() > record.expiresAt) {
    accessTokens.delete(token);
    res.setHeader('WWW-Authenticate', 'Bearer error="invalid_token"');
    return sendJson(res, 401, { error: 'invalid_token', error_description: 'Token has expired.' });
  }

  return sendJson(res, 200, {
    sub: record.username,
    name: 'Administrator',
    preferred_username: record.username,
    email: `${record.username}@example.com`,
    email_verified: true,
    scope: record.scope,
  });
}

// ---- Server ----
const server = http.createServer(async (req, res) => {
  try {
    const parsedUrl = new URL(req.url, `http://localhost:${PORT}`);
    const pathname = parsedUrl.pathname;
    const query = Object.fromEntries(parsedUrl.searchParams.entries());

    if (req.method === 'OPTIONS') {
      res.writeHead(204, {
        'Access-Control-Allow-Origin': '*',
        'Access-Control-Allow-Methods': 'GET,POST,OPTIONS',
        'Access-Control-Allow-Headers': 'Content-Type, Authorization',
      });
      return res.end();
    }

    if (pathname === '/' && req.method === 'GET') {
      return sendHtml(res, 200, renderInfoPage());
    }

    if (pathname === '/authorize' && req.method === 'GET') {
      return handleAuthorizeGet(req, res, query);
    }

    if (pathname === '/authorize' && req.method === 'POST') {
      return await handleAuthorizePost(req, res);
    }

    if (pathname === '/token' && req.method === 'POST') {
      return await handleToken(req, res);
    }

    if (pathname === '/userinfo' && (req.method === 'GET' || req.method === 'POST')) {
      return handleUserinfo(req, res);
    }

    return sendJson(res, 404, { error: 'not_found', error_description: `No route for ${req.method} ${pathname}` });
  } catch (err) {
    return sendJson(res, 500, { error: 'server_error', error_description: err.message });
  }
});

server.listen(PORT, () => {
  const base = `http://localhost:${PORT}`;
  const line = '─'.repeat(64);

  console.log(`\n${line}`);
  console.log(`🔐  Mock OAuth2 Auth Server`);
  console.log(`    Listening at ${base}`);
  console.log(line);

  console.log(`\n👤 User credentials`);
  console.log(`   username : ${VALID_USERNAME}`);
  console.log(`   password : ${VALID_PASSWORD}`);

  console.log(`\n🆔 Client credentials`);
  console.log(`   client_id     : ${CLIENT_ID}`);
  console.log(`   client_secret : ${CLIENT_SECRET}`);

  console.log(`\n1) AUTHORIZATION ENDPOINT`);
  console.log(`   GET ${base}/authorize`);
  console.log(`   Accepts (query params):`);
  console.log(`     response_type   required, must be "code"`);
  console.log(`     client_id       required, must be "${CLIENT_ID}"`);
  console.log(`     redirect_uri    required, where to send the code back to`);
  console.log(`     scope           optional, e.g. "openid profile"`);
  console.log(`     state           optional, opaque value echoed back for CSRF protection`);
  console.log(`   -> renders a login page; on success redirects to`);
  console.log(`      <redirect_uri>?code=<auth_code>&state=<state>`);

  console.log(`\n2) TOKEN ENDPOINT`);
  console.log(`   POST ${base}/token`);
  console.log(`   Content-Type: application/x-www-form-urlencoded  (or application/json)`);
  console.log(`   Accepts (body params):`);
  console.log(`     grant_type      required, must be "authorization_code"`);
  console.log(`     code            required, the code returned by /authorize`);
  console.log(`     redirect_uri    optional, must match the one used in /authorize if sent`);
  console.log(`     client_id       required, must be "${CLIENT_ID}"`);
  console.log(`     client_secret   required, must be "${CLIENT_SECRET}"`);
  console.log(`                     (or send both via HTTP Basic auth header instead of body)`);
  console.log(`   -> returns JSON: { access_token, token_type, expires_in, refresh_token, scope }`);

  console.log(`\n3) USERINFO ENDPOINT`);
  console.log(`   GET ${base}/userinfo`);
  console.log(`   Accepts (header):`);
  console.log(`     Authorization: Bearer <access_token>   required`);
  console.log(`   -> returns JSON: { sub, name, preferred_username, email, email_verified, scope }`);

  console.log(`\n${line}\n`);
});