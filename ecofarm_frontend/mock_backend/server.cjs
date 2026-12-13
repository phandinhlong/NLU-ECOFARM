// Minimal mock backend for Playwright tests (CommonJS)
const http = require('http');
const url = require('url');

const PORT = 8082;
const PREFIX = '/ecofarm_backend-1.0-SNAPSHOT';

const server = http.createServer((req, res) => {
  const parsed = url.parse(req.url, true);
  const path = parsed.pathname || '';

  // Handle login endpoint
  if (req.method === 'POST' && path === `${PREFIX}/api/v1/auths/login`) {
    let body = '';
    req.on('data', chunk => (body += chunk));
    req.on('end', () => {
      res.writeHead(200, { 'Content-Type': 'application/json' });
      let email = '';
      try { const data = JSON.parse(body); email = data.email || ''; } catch (_) {}
      res.end(JSON.stringify({ token: 'mock-token', user: { email } }));
    });
    return;
  }

  // Default empty success response for any other route
  res.writeHead(200, { 'Content-Type': 'application/json' });
  res.end(JSON.stringify({}));
});

server.listen(PORT, () => {
  console.log(`Mock backend listening on http://localhost:${PORT}`);
});
