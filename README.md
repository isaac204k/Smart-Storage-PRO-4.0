# Smart Storage PRO (Fabric, Minecraft Java 26.4)

## Estado de verificación (léelo primero)
- **No se ha compilado contra Minecraft ni se ha probado dentro del juego.** El entorno donde se escribió no tenía acceso a los servidores de Mojang ni de Fabric.
- El motor que mueve objetos sí se ha probado (60 000 operaciones aleatorias sin duplicar ni perder nada).
- El resto pasó una comprobación de tipos con clases sustitutas (sin los códecs de guardado). Las APIs se contrastaron en parte con Fabric API 26.4 y los parches de NeoForge 26.4; otras siguen sin confirmar. Puede haber errores de compilación.

## Compilar
Necesitas JDK 25 e internet.

    ./gradlew build          (Windows: gradlew.bat build)

El mod queda en `build/libs/smart-storage-pro-1.0.0.jar` (no el de `-sources`).
Sin instalar nada: sube la carpeta a un repositorio de GitHub y la acción `build` generará el jar como artefacto.

Instalación: Fabric Loader 0.20.1+, Fabric API para 26.4 y el jar en `mods/` (cliente y servidor).

## Uso
1. Fabrica el **Terminal**: fila 1 hierro, panel de cristal, hierro; fila 2 redstone, cofre, redstone; fila 3 hierro, comparador, hierro.
2. Fabrica el **Vinculador**: en diagonal, redstone (arriba derecha), lingote de hierro (centro), palo (abajo izquierda).
3. Coloca el terminal y haz clic. En **Cofres**, pulsa «Añadir cofres cercanos» (8 bloques), o usa el Vinculador: clic en el terminal y después en cada cofre.
4. Clic en una pila de tu inventario (abajo) para guardarla. Selecciona un objeto de la lista para retirarlo.

## Detalles
- **Guardar**: todas las pilas del objeto elegido. **Guardar iguales**: lo que ya existe en la red. **Guardar todo**: inventario sin la barra rápida.
- **Organizar cofres** fusiona y reordena el contenido de los cofres cargados. **Ordenar** solo cambia la lista.
- La búsqueda usa nombres en español sin distinguir tildes. El resto del texto de las descripciones emergentes sigue el idioma del juego.
- Las categorías se deducen con reglas; algún objeto puede quedar en una discutible. Los filtros personalizados lo complementan.
- Excluir un objeto lo oculta de la lista; se restaura en Configuración > Filtros.
- Los cofres en zonas no cargadas aparecen como «No cargado» y su contenido no se muestra ni cuenta.
- Las redes son privadas por defecto; los operadores pueden administrarlas todas.
- Favoritos, mínimos, filtros e historial son preferencias de tu cliente (`config/smartstoragepro.json`). Las redes se guardan con el mundo.
- Otros contenedores: implementa `ContainerAdapter` y regístralo en `ContainerAdapters`.

## Prueba en el juego (haz copia del mundo)
1. Conecta un cofre simple y uno doble: el doble debe contar 54 ranuras una sola vez.
2. Cuenta un objeto, guárdalo, retíralo y comprueba que la cantidad no cambia.
3. Llena los cofres y el inventario: lo que no quepa debe quedarse donde estaba.
4. Pulsa «Organizar cofres» y vuelve a contar.
5. Rompe media parte de un cofre doble: la otra debe seguir conectada.
6. Reinicia el mundo: redes y cofres deben conservarse.
7. En multijugador, comprueba que otro jugador no abre una red privada.

## Estructura
`core` motor de transferencia · `storage` redes, guardado y contenedores · `network` paquetes · `registry`/`block` contenido · `src/client` interfaz.
