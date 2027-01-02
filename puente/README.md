# Puente a Google Cloud Run

Algunos operadores bloquean a ratos la dirección del buzón (`server/`). La app prueba entonces este
puente, que reenvía `/app/ping`, `/app/wait` y `/app/result` al buzón. No guarda ni registra nada y
no tiene secretos: la clave la comprueba el buzón. Claude sigue hablando con el buzón.

- Pruebas: `npm test` (Node 22).
- Permiso, una sola vez: `permiso-google.sh` en Cloud Shell.
- Publicación: `.github/workflows/puente.yml`, limitada a una instancia.
- Coste: dentro del cupo gratuito de Cloud Run para un uso ocasional; requiere cuenta de pago con
  tarjeta y tiene un aviso de presupuesto, que avisa pero no corta.
