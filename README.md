# Pliego · Editor de PDF (Android nativo)

Aplicación Android nativa escrita en **Kotlin** y **Jetpack Compose (Material Design 3)** que conserva las funciones, el idioma español y el diseño visual del editor de PDF **Pliego**.

## Características principales

- **Edición visual directa sobre la página**: edita texto existente, añade cuadros de texto, resaltados e imágenes (usando el Selector de Fotos del sistema sin permisos amplios de almacenamiento), mueve y redimensiona bloques con gestos táctiles, y deshaz/rehace hasta 120 cambios.
- **Gestión de páginas y vista previa**: miniatura de páginas en tiempo real con `PdfRenderer`, reordenamiento, duplicación, páginas en blanco, eliminación y zoom con pellizco.
- **Búsqueda y reemplazo**: búsqueda insensible o sensible a mayúsculas en todo el documento con navegación entre coincidencias y reemplazo individual o global.
- **OCR sin conexión**: reconocimiento óptico de caracteres en imágenes y escaneos con **ML Kit** en el dispositivo.
- **Estructura avanzada**: pestañas de **Columnas** (orden de lectura y reflujo de texto), **Tablas** (detección automática, cuadrícula manual y exportación CSV) y **Formularios** (edición y creación de campos AcroForm).
- **Herramientas PDF**: unir, extraer páginas, girar, numerar, marca de agua, proteger con contraseña, comprimir, comparar versiones y extraer texto.
- **Exportación y proyectos editables**: guarda como PDF, proyecto `.pliego`, Word (`.docx`), Excel (`.xlsx`), imágenes (`.png`/`.jpg`/`.zip`) y texto (`.txt`) mediante Storage Access Framework (SAF).
- **Asistente IA opcional**: compatible con Ollama local/red local (`127.0.0.1` o IPv4 privada `:11434`) y proveedores en la nube con claves temporales solo en sesión y confirmación previa al envío.

## Diseño adaptativo

- En teléfonos (`< 840.dp`), los paneles de Páginas, Propiedades y Asistente IA se muestran como paneles deslizables.
- En tablets y plegables (`>= 840.dp`), se muestran como barras laterales persistentes junto al lienzo del documento.
