import { createServer, request } from 'node:http'
import { createReadStream, existsSync, statSync } from 'node:fs'
import { resolve, sep, extname } from 'node:path'

const root = resolve('.tmp/final-system-qa-current/v1-dist')
const types = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css',
  '.woff2': 'font/woff2', '.svg': 'image/svg+xml', '.png': 'image/png', '.json': 'application/json' }
createServer((req, res) => {
  const path = new URL(req.url, 'http://127.0.0.1:3300').pathname
  if (path.startsWith('/api/')) {
    const upstream = request({ hostname: '127.0.0.1', port: 19090, path: req.url,
      method: req.method, headers: { ...req.headers, host: '127.0.0.1:19090', origin: 'http://127.0.0.1:3301' } },
    reply => {
      res.writeHead(reply.statusCode, reply.headers)
      reply.pipe(res)
    })
    upstream.on('error', () => res.writeHead(502).end())
    req.pipe(upstream)
    return
  }
  const candidate = resolve(root, '.' + decodeURIComponent(path))
  if (candidate !== root && !candidate.startsWith(root + sep)) {
    res.writeHead(403).end()
    return
  }
  const file = existsSync(candidate) && statSync(candidate).isFile() ? candidate : resolve(root, 'index.html')
  res.writeHead(200, { 'Content-Type': types[extname(file)] || 'application/octet-stream' })
  createReadStream(file).pipe(res)
}).listen(3300, '127.0.0.1', () => console.log('Original frontend fixture preview at 127.0.0.1:3300'))
