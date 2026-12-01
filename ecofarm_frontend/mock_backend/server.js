// Minimal mock backend to satisfy Playwright e2e tests
const http = require('http');
const url = require('url');

const server = http.createServer((req, res) => {
  const parsed = url.parse(req.url, true);
  // Simple handler for login endpoint
  if (req.method === 'POST' && parsed.pathname.endsWith('/login')) {
    let body = '';
    req.on('data', chunk => (body += chunk));
    req.on('end', () => {
      res.writeHead(200, { 'Content-Type': 'application/json' });
      // Return a dummy token and echo email if provided
      let email = '';
      try { const data = JSON.parse(body); email = data.email || ''; } catch (_) {}
      res.end(JSON.stringify({ token: 'mock-token', user: { email } }));
    });
    return;
  }
  // Default handler for any other route – return empty success JSON
  res.writeHead(200, { 'Content-Type': 'application/json' });
  res.end(JSON.stringify({}));
});

server.listen(8080, () => {
  console.log('Mock backend listening on http://localhost:8080');
});
