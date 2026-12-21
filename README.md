# app-fono

Prontuário e controle financeiro para uma fonoaudióloga com pacientes particulares. App Android nativo (Kotlin, Jetpack Compose, Room), de uso offline.

## Funcionalidades

- Cadastro de pacientes, com CPF opcional e valor de sessão próprio.
- Agenda semanal, remarcação, repetição semanal e aviso de conflito de horário.
- Evolução por sessão, com fotos e áudios opcionais.
- Pagamento via Pix por sessão ou do mês inteiro, com data de pagamento e saldo devedor.
- Falta cobrada ou não cobrada, decidida caso a caso.
- Notificação antes de cada sessão.
- PDF por paciente com total de sessões, dias e saldo. O PDF não inclui dados clínicos.
- Backup em arquivo único, com senha opcional, que pode ser salvo no Google Drive.

## Compilar

Requer JDK 17 ou superior e Android SDK 36.

```
./gradlew assembleDebug
```

Para gerar a versão assinada (`./gradlew assembleRelease`), crie `keystore.properties` na raiz com `storeFile`, `storePassword`, `keyAlias` e `keyPassword`. Use sempre a mesma chave: o Android só atualiza o app sem apagar os dados se a assinatura for igual.

## Decisões

- O app não declara a permissão `INTERNET`. A exportação para o Drive passa pelo seletor de arquivos do Android.
- O valor é copiado para a sessão no agendamento. Mudar o preço do paciente não altera dívidas antigas.
- O banco não é criptografado e o app não pede senha no MVP. A proteção no aparelho é o bloqueio de tela.
- Não há migração destrutiva: mudar o esquema do Room exige escrever a migração.
