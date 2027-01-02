# Buzón de LaserPlan para Claude

Servidor mínimo (Cloudflare Workers, plan gratuito) que pasa las consultas de Claude a la app.
No calcula geometría ni guarda el proyecto. Sin dependencias en ejecución; `wrangler` (MIT o
Apache-2.0) solo se usa en GitHub Actions para publicarlo.

## Puesta en marcha (una vez)

1. Crear una cuenta gratuita en https://dash.cloudflare.com/sign-up.
2. En «Workers & Pages», abrirlo una vez y elegir el subdominio `workers.dev`.
3. Copiar el **Account ID** (aparece en esa misma página).
4. Crear un permiso en «My Profile → API Tokens → Create Token», plantilla **Edit Cloudflare Workers**.
5. En GitHub, repositorio → Settings → Secrets and variables → Actions, crear:
   - `CLOUDFLARE_ACCOUNT_ID`
   - `CLOUDFLARE_API_TOKEN`
   - `LASERPLAN_CLAVE`: una clave inventada por ti, de 12 caracteres o más.
6. En la pestaña Actions, abrir la última ejecución de «LaserPlan servidor» y «Re-run all jobs».
   La dirección publicada aparece en el registro: `https://laserplan-buzon.<subdominio>.workers.dev`.

## Conectar

- **App:** inicio → «Conectar con Claude» → dirección y clave.
- **Claude:** Settings → Connectors → «Add custom connector» → la dirección terminada en `/mcp`.
  En la página que se abre, escribir la clave.

La clave no se escribe nunca en un chat ni en el repositorio. Para anular todos los permisos,
cambiar `LASERPLAN_CLAVE` y volver a publicar.
