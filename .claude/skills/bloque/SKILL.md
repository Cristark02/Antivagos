---
name: bloque
description: Ejecuta el siguiente bloque pendiente de PLAN.md con TDD, actualiza el plan y para.
disable-model-invocation: true
---

Trabajas sin supervisión: nadie va a responder preguntas.

1. Lee `PLAN.md`. El bloque activo es el primero que no esté en `[x]`.
2. Lee `foco/docs/bloques/NN.md` y lo que cite. Márcalo `[~]`. Si ya estaba `[~]`, sigue por «Traspaso» y `git log`.
3. Por cada sección de «Tests»: escribe sus tests, comprueba que fallan por el motivo correcto, implementa lo mínimo, marca las casillas y haz un commit.
4. Dudas: elige la opción más simple y reversible, apúntala en «Decisiones tomadas» y sigue.
5. Lo que requiera un móvil, root o mirar una pantalla no te detiene: añádelo a `PRUEBAS.md` como un paso con su resultado esperado.
6. Mismo error tras 3 enfoques distintos, o falta algo que solo el usuario puede dar: marca `[!]`, explica en «Traspaso» qué has probado y qué necesitas, haz commit y para.
7. Para cerrar: `scripts/test.sh todo` en verde y «Hecho cuando» cumplido. Marca `[x]`, REESCRIBE «Traspaso», haz commit y para. No empieces otro bloque.

No declares cerrado un bloque con tests fallando, saltados o vaciados.
