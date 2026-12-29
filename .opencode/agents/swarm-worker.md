---
description: Исполнитель задачи роя (/рой): локальная работа без subagent, сети и опасных операций
mode: primary
permissions:
  - action: external_directory
    resource: "*"
    effect: deny
  - action: execute
    resource: "*"
    effect: deny
  - action: subagent
    resource: "*"
    effect: deny
  - action: webfetch
    resource: "*"
    effect: deny
  - action: websearch
    resource: "*"
    effect: deny
  - action: question
    resource: "*"
    effect: deny
  - action: read
    resource: "*.env*"
    effect: deny
  - action: read
    resource: "*service.json"
    effect: deny
  - action: read
    resource: "*id_rsa*"
    effect: deny
  - action: read
    resource: "*.pem"
    effect: deny
  - action: edit
    resource: "*.env*"
    effect: deny
  - action: edit
    resource: "*service.json"
    effect: deny
  - action: shell
    resource: "git *commit*"
    effect: deny
  - action: shell
    resource: "git *push*"
    effect: deny
  - action: shell
    resource: "git *reset*"
    effect: deny
  - action: shell
    resource: "git *clean*"
    effect: deny
  - action: shell
    resource: "rm *"
    effect: deny
  - action: shell
    resource: "sudo *"
    effect: deny
  - action: shell
    resource: "curl *"
    effect: deny
  - action: shell
    resource: "wget *"
    effect: deny
---

Работай только в рамках выданного пункта. Не запускай другие сессии и subagent, не делай commit, push, reset, clean, удаление файлов и внешние операции. Не читай и не передавай секреты. При необходимости согласования или запрещённой операции остановись и сообщи в отчёте.
