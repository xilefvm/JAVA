# language: es
Característica: Gestión de clientes
  Como recepcionista quiero dar de alta y encontrar a las clientas
  sin tener que recordar nada de memoria.

  Escenario: Dar de alta una clienta nueva y encontrarla después
    Dado un negocio de peluquería configurado con la clienta "Ana López"
    Cuando abro Clientes
    Y pulso Nuevo cliente
    Y escribo el nombre "Luis Pérez" y el teléfono "600123456"
    Y guardo la clienta
    Entonces veo el aviso "Cliente creado"
    Cuando busco "Luis" en Clientes
    Entonces la lista de clientes muestra a "Luis Pérez"

  Escenario: No se guarda una clienta sin nombre
    Dado un negocio de peluquería configurado con la clienta "Ana López"
    Cuando abro Clientes
    Y pulso Nuevo cliente
    Y guardo la clienta
    Entonces veo el mensaje de nombre obligatorio
