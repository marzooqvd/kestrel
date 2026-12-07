import http from 'node:http';
import https from 'node:https';

const PORT = Number(process.env.STRIPE_PROXY_PORT ?? 12111);
const UPSTREAM = 'api.stripe.com';
const faults = [];
const seen = [];

function takeFault(method, path) {
  const index = faults.findIndex((f) => f.method === method && path.startsWith(f.path));
  if (index < 0) return null;
  const fault = faults[index];
  if (--fault.times <= 0) faults.splice(index, 1);
  return fault;
}

function forward(req, body, onResponse) {
  const upstream = https.request(
    { host: UPSTREAM, port: 443, method: req.method, path: req.url, headers: { ...req.headers, host: UPSTREAM } },
    onResponse,
  );
  upstream.on('error', (error) => onResponse(null, error));
  upstream.end(body);
}

function control(req, res, body) {
  if (req.method === 'POST' && req.url === '/__faults') {
    faults.push(JSON.parse(body.toString()));
    res.writeHead(204).end();
  } else if (req.method === 'DELETE' && req.url === '/__faults') {
    faults.length = 0;
    seen.length = 0;
    res.writeHead(204).end();
  } else if (req.method === 'GET' && req.url === '/__seen') {
    res.writeHead(200, { 'content-type': 'application/json' }).end(JSON.stringify(seen));
  } else {
    res.writeHead(404).end();
  }
}

http
  .createServer((req, res) => {
    const chunks = [];
    req.on('data', (c) => chunks.push(c));
    req.on('end', () => {
      const body = Buffer.concat(chunks);
      if (req.url.startsWith('/__')) return control(req, res, body);
      const path = req.url.split('?')[0];
      seen.push({ method: req.method, path, idempotencyKey: req.headers['idempotency-key'] ?? null });
      const fault = takeFault(req.method, path);
      if (fault?.mode === 'drop-before') return req.socket.destroy();
      if (fault?.mode === 'status') {
        return res.writeHead(fault.status, { 'content-type': 'application/json' }).end(JSON.stringify(fault.body ?? {}));
      }
      forward(req, body, (upstream, error) => {
        if (error) return res.writeHead(502).end(error.message);
        if (fault?.mode === 'hang-after-forward') {
          upstream.resume();
          return;
        }
        res.writeHead(upstream.statusCode, upstream.headers);
        upstream.pipe(res);
      });
    });
  })
  .listen(PORT, () => console.log(`stripe proxy on :${PORT} -> ${UPSTREAM}`));
