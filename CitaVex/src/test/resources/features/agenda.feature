# language: es
Característica: Agenda diaria
  Como recepcionista quiero ver, crear y cambiar las citas del día
  para atender a cada clienta sin errores de horario.

  Escenario: Agendar una cita en una hora libre
    Dado un negocio de peluquería configurado con la clienta "Ana López"
    Cuando abro la agenda
    Y voy al día siguiente en la agenda
    Y pulso Nueva cita
    Y elijo la clienta "Ana López" y el servicio "Corte"
    Y elijo la hora "11:00"
    Y confirmo la cita
    Entonces veo el aviso "Cita agendada"
    Y la agenda muestra la cita de "Ana López" a las "11:00"

  Escenario: Un horario ya ocupado avisa antes de guardar
    Dado un negocio de peluquería configurado con la clienta "Ana López"
    Y ya existe una cita de "Ana López" mañana a las "10:00"
    Cuando abro la agenda
    Y voy al día siguiente en la agenda
    Y pulso Nueva cita
    Y elijo la clienta "Ana López" y el servicio "Corte"
    Y escribo la hora "10:00"
    Y confirmo la cita
    Entonces veo el aviso de horario ocupado

  Escenario: Reprogramar una cita con doble clic
    Dado un negocio de peluquería configurado con la clienta "Ana López"
    Y ya existe una cita de "Ana López" mañana a las "10:00"
    Cuando abro la agenda
    Y voy al día siguiente en la agenda
    Y hago doble clic en la cita de "Ana López"
    Y elijo la hora "12:00" en la reprogramación
    Y guardo los cambios
    Entonces veo el aviso "Cita reprogramada"
    Y la agenda muestra la cita de "Ana López" a las "12:00"

  Escenario: Cancelar una cita libera el hueco
    Dado un negocio de peluquería configurado con la clienta "Ana López"
    Y ya existe una cita de "Ana López" mañana a las "10:00"
    Cuando abro la agenda
    Y voy al día siguiente en la agenda
    Y selecciono la cita de "Ana López"
    Y cancelo la cita y confirmo
    Entonces veo el aviso "Cita cancelada"

  Escenario: Abrir la reprogramación de una cita solo con el teclado
    Dado un negocio de peluquería configurado con la clienta "Ana López"
    Y ya existe una cita de "Ana López" mañana a las "10:00"
    Cuando abro la agenda
    Y voy al día siguiente en la agenda
    Y selecciono la cita de "Ana López"
    Y pulso la tecla "ENTER"
    Entonces veo el título "Reprogramar cita"

  Escenario: Confirmar una cita pendiente
    Dado un negocio de peluquería configurado con la clienta "Ana López"
    Y ya existe una cita de "Ana López" mañana a las "10:00"
    Cuando abro la agenda
    Y voy al día siguiente en la agenda
    Y selecciono la cita de "Ana López"
    Y confirmo la cita seleccionada
    Entonces veo el aviso "Cita confirmada"
