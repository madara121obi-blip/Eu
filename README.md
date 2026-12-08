# R75 Controller

Aplicativo Android para diagnóstico e, em etapas posteriores, configuração do Royal Kludge R75 padrão por USB OTG.

## Estado atual

**Versão 0.1.0 — diagnóstico USB.**

- Identifica o teclado pelo VID/PID conhecido: `342D:E484`.
- Lista interfaces e endpoints USB expostos pelo Android.
- Solicita a permissão USB oficial do Android.
- Não envia comandos HID, não altera RGB, não remapeia teclas e não grava firmware.

## Requisitos

- Android 6.0 ou superior com suporte a USB Host/OTG.
- Royal Kludge R75 padrão conectado por cabo USB.
- Firmware original mantido.

## Gerar APK

O GitHub Actions compila o APK automaticamente em cada push na branch `main`, ou manualmente em Actions → Build Android APK → Run workflow.

O arquivo gerado fica nos artefatos da execução como `R75-Controller-debug`.

## Próximas etapas

1. Validar enumeração e permissão USB no aparelho.
2. Identificar com segurança a interface Raw HID VIA/QMK.
3. Fazer leitura de protocolo sem gravar dados.
4. Implementar RGB e, depois, remapeamento após confirmar a matriz do teclado.

Nenhuma etapa posterior deve atualizar ou substituir o firmware sem solicitação explícita do usuário.
