// Sin el menú del botón derecho, que ofrece guardar el vídeo. El de los tres puntos lo quita `controlslist`.
document.querySelector('.trailer video').addEventListener('contextmenu', (e) => e.preventDefault());
