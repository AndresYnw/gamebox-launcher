# GameBox Home

Pantalla de inicio ligera para una TV box Android 7.1.2 (Amlogic GXL, 2 GB de RAM).
Java sin librerías externas. Barra superior, área destacada y filas: Streaming, Favoritos y Todas las apps.

- OK abre; mantener OK o pulsar Menú marca un favorito; Atrás no hace nada en Inicio.
- El APK se genera solo en GitHub Actions y queda en **Releases**.
- Es una compilación de depuración. La firma se guarda en la caché de Actions; si la caché
  se pierde, hay que desinstalar antes de actualizar (se pierden los favoritos).
- Apps muestra todas en cuadrícula. El servicio opcional "Volumen GameBox" dibuja una barra
  de volumen de TV; solo atiende las teclas de volumen.
