// Servidor del frontend de STAGING: sirve la compilacion (dist/) detras de una contrasena.
//
// Render no permite proteger con contrasena un sitio estatico, asi que en staging el frontend
// se despliega como servicio web con este servidor (en produccion sigue siendo un sitio
// estatico y este fichero no se usa). Sin la contrasena no se sirve nada, ni la web ni la API,
// aunque se conozca la direccion.
//
// Como funciona el acceso:
//   - La primera visita recibe un 401 y el navegador pide usuario y contrasena (HTTP Basic).
//   - Con la contrasena correcta se entrega una cookie firmada (HttpOnly) de 12 horas. A partir
//     de ahi basta la cookie. Hace falta porque las llamadas a /api ya llevan su propia cabecera
//     Authorization (el token de sesion de Supabase) y el navegador no anade la contrasena a esas
//     peticiones; la cookie, en cambio, viaja en todas.
//   - Las pruebas automaticas pueden enviar la cabecera Basic en cada peticion o quedarse con la
//     cookie (Playwright: httpCredentials).
//
// /api/* se reenvia al backend de staging, igual que la regla de reescritura del sitio estatico
// de produccion, para que el frontend siga llamando a rutas relativas.
//
// Sin dependencias: solo modulos de Node.
//
// Variables de entorno:
//   STAGING_USER, STAGING_PASSWORD  credenciales de acceso (obligatorias; sin ellas no arranca)
//   API_ORIGIN                      backend de staging, p. ej. https://epistelaris-api-staging.onrender.com
//   PORT                            lo fija Render (por defecto 4173)
import http from 'node:http'
import https from 'node:https'
import fs from 'node:fs'
import path from 'node:path'
import crypto from 'node:crypto'
import { fileURLToPath } from 'node:url'

const DIST = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', 'dist')
const PORT = Number(process.env.PORT || 4173)
const USER = process.env.STAGING_USER || ''
const PASSWORD = process.env.STAGING_PASSWORD || ''
const API_ORIGIN = process.env.API_ORIGIN ? new URL(process.env.API_ORIGIN) : null
const COOKIE = 'epistelaris_staging'
const COOKIE_MAX_AGE_S = 12 * 60 * 60

if (!USER || !PASSWORD) {
  console.error('Faltan STAGING_USER y STAGING_PASSWORD: el servidor de staging no arranca sin contraseña.')
  process.exit(1)
}

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.webp': 'image/webp',
  '.ico': 'image/x-icon',
  '.txt': 'text/plain; charset=utf-8',
  '.xml': 'application/xml; charset=utf-8',
  '.woff2': 'font/woff2',
  '.map': 'application/json; charset=utf-8',
}

const expectedBasic = Buffer.from(`${USER}:${PASSWORD}`)
// La clave de firma sale de las credenciales: cambiar la contrasena invalida todas las cookies.
const signingKey = crypto.createHash('sha256').update(`cookie:${USER}:${PASSWORD}`).digest()

const sameBytes = (a, b) => a.length === b.length && crypto.timingSafeEqual(a, b)

function basicOk(req) {
  const header = req.headers.authorization || ''
  return header.startsWith('Basic ') && sameBytes(Buffer.from(header.slice(6), 'base64'), expectedBasic)
}

function sign(expires) {
  return crypto.createHmac('sha256', signingKey).update(String(expires)).digest('base64url')
}

function cookieOk(req) {
  const match = (req.headers.cookie || '').match(new RegExp(`(?:^|;\\s*)${COOKIE}=(\\d+)\\.([\\w-]+)`))
  if (!match) return false
  const [, expires, signature] = match
  return Number(expires) > Date.now() / 1000 && sameBytes(Buffer.from(signature), Buffer.from(sign(expires)))
}

function issueCookie(req, res) {
  const expires = Math.floor(Date.now() / 1000) + COOKIE_MAX_AGE_S
  const secure = req.headers['x-forwarded-proto'] === 'https' ? '; Secure' : ''
  res.setHeader('Set-Cookie',
    `${COOKIE}=${expires}.${sign(expires)}; Max-Age=${COOKIE_MAX_AGE_S}; Path=/; HttpOnly; SameSite=Lax${secure}`)
}

// Al backend no le llegan ni la contrasena de staging ni la cookie de acceso.
function headersForApi(req) {
  const headers = { ...req.headers, host: API_ORIGIN.host }
  if ((headers.authorization || '').startsWith('Basic ')) delete headers.authorization
  if (headers.cookie) {
    const rest = headers.cookie.split(/;\s*/).filter((c) => !c.startsWith(`${COOKIE}=`)).join('; ')
    if (rest) headers.cookie = rest
    else delete headers.cookie
  }
  return headers
}

function proxyToApi(req, res) {
  if (!API_ORIGIN) {
    res.writeHead(502, { 'Content-Type': 'text/plain; charset=utf-8' })
    return res.end('API_ORIGIN no configurado')
  }
  const client = API_ORIGIN.protocol === 'https:' ? https : http
  const upstream = client.request({
    protocol: API_ORIGIN.protocol,
    hostname: API_ORIGIN.hostname,
    port: API_ORIGIN.port || undefined,
    method: req.method,
    path: req.url,
    headers: headersForApi(req),
  }, (apiRes) => {
    res.writeHead(apiRes.statusCode || 502, apiRes.headers)
    apiRes.pipe(res)
  })
  upstream.on('error', (err) => {
    console.error('Error al reenviar al backend:', err.message)
    if (!res.headersSent) res.writeHead(502, { 'Content-Type': 'text/plain; charset=utf-8' })
    res.end('Backend de staging no disponible')
  })
  req.pipe(upstream)
}

function serveStatic(req, res) {
  let urlPath
  try {
    urlPath = decodeURIComponent(new URL(req.url, 'http://x').pathname)
  } catch {
    res.writeHead(400)
    return res.end()
  }
  let file = path.normalize(path.join(DIST, urlPath))
  if (!file.startsWith(DIST)) {
    res.writeHead(400)
    return res.end()
  }
  // Rutas de la aplicacion (React Router): lo que no sea un fichero sirve index.html.
  if (!fs.existsSync(file) || fs.statSync(file).isDirectory()) {
    file = path.join(DIST, 'index.html')
  }
  const headers = { 'Content-Type': MIME[path.extname(file).toLowerCase()] || 'application/octet-stream' }
  // Los ficheros con hash en el nombre (assets/) no cambian nunca; index.html si.
  headers['Cache-Control'] = urlPath.startsWith('/assets/') ? 'public, max-age=31536000, immutable' : 'no-cache'
  res.writeHead(200, headers)
  fs.createReadStream(file).pipe(res)
}

http.createServer((req, res) => {
  res.setHeader('X-Robots-Tag', 'noindex, nofollow')

  // Comprobacion de salud de Render: no expone nada.
  if (req.url === '/healthz') {
    res.writeHead(200, { 'Content-Type': 'text/plain' })
    return res.end('ok')
  }

  const conClave = basicOk(req)
  if (!conClave && !cookieOk(req)) {
    res.writeHead(401, {
      'WWW-Authenticate': 'Basic realm="Epistelaris staging", charset="UTF-8"',
      'Content-Type': 'text/plain; charset=utf-8',
    })
    return res.end('Acceso restringido')
  }
  if (conClave) issueCookie(req, res)

  if (req.url.startsWith('/api/')) return proxyToApi(req, res)
  serveStatic(req, res)
}).listen(PORT, () => {
  console.log(`Frontend de staging en :${PORT} (API -> ${API_ORIGIN ? API_ORIGIN.origin : 'sin configurar'})`)
})
