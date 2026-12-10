# language: es
Característica: Primer uso del negocio
  Como dueña de un negocio nuevo quiero que la app se adapte a mi actividad
  en un par de pasos, sin configurar cada cosa a mano.

  Escenario: El asistente configura el tipo de negocio
    Dado un negocio nuevo que todavía no se ha configurado
    Entonces veo el asistente de bienvenida
    Cuando elijo el tipo "Clínica o consulta" y pulso Empezar
    Entonces veo el aviso "Listo"

  Escenario: El asistente solo sale la primera vez en este equipo
    Dado un negocio nuevo que todavía no se ha configurado
    Cuando elijo el tipo "Peluquería o estética" y pulso Empezar
    Entonces veo el aviso "Listo"
    Cuando reinicio la aplicación
    Entonces no aparece el asistente de bienvenida
