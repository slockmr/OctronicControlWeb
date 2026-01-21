// Navegación entre secciones
const navLinks = document.querySelectorAll('.nav-link');
const sections = document.querySelectorAll('.content-section');

navLinks.forEach(link => {
    link.addEventListener('click', (e) => {
        e.preventDefault();
        
        // Remover clase active de todos los links
        navLinks.forEach(l => l.classList.remove('active'));
        link.classList.add('active');
        
        // Ocultar todas las secciones
        sections.forEach(s => s.classList.remove('active'));
        
        // Mostrar la sección seleccionada
        const sectionId = link.getAttribute('data-section') + '-section';
        document.getElementById(sectionId).classList.add('active');
    });
});
