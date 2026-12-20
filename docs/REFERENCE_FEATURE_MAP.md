# Referência de funcionalidades — Nova Bubble

Este documento registra uma análise funcional baseada na descrição pública do Asphalt Launcher, sem copiar código, recursos proprietários, imagens ou ativos do aplicativo original.

Fonte pública consultada: https://www.asphaltlauncher.com/

## Fluxo e interface de referência
- Configuração inicial com três permissões/itens: exibir bolha sobre outros apps, manter execução e controle por acessibilidade.
- Dock flutuante com Start/Stop, Rod, Settings e fechar.
- Seleção de macro/jogo (a referência pública destaca Fisch).
- Seleção da vara em modo automático (leitura do slot 1 da hotbar) ou manual, com confirmação do resultado e opção de perfil Default quando não há perfil próprio.
- Opção de equipar automaticamente a vara que está no slot 1 quando ela ainda não está na mão.
- Temporização de arremesso automática ou manual, com duração do toque e atraso de reinício configuráveis.
- Regras de comportamento por raridade de peixe.
- Recuperação quando a execução fica sem progresso por cerca de 10 segundos e retomada quando o usuário inicia manualmente ou no meio de uma fisgada.
- Preferências independentes: auto shake, auto reel, auto cast, camera mode, auto equip rod, ignore minigames.
- Regras por raridade e configuração de tempo de arremesso.
- Captura de tela processada localmente no aparelho para localizar elementos de jogo.
- Diagnóstico local e opcional, sem upload automático de capturas.

## Estado no Nova Bubble
- [x] Serviço de sobreposição e bolha inicial.
- [x] Serviço de Acessibilidade com reprodução de toques cadastrados manualmente.
- [x] Preferências Fisch persistidas localmente (auto shake/reel/cast, câmera, equipar vara, ignorar minigames, detecção de vara, tempo manual).
- [ ] Dock compacto com Start/Stop/Rod/Settings/fechar.
- [ ] Fluxo de captura MediaProjection.
- [ ] Pipeline local de visão computacional para localizar SHAKE e a área do minigame de pesca.
- [ ] Perfis de vara e parâmetros por vara, incluindo perfil Default e confirmação da leitura do slot 1.
- [ ] Temporização automática/manual do arremesso e ajuste de duração/atraso.
- [ ] Regras configuráveis por raridade e recuperação de travamentos após período sem progresso.
- [ ] Regras por raridade.
- [ ] Recuperação de execução parada e limites de segurança.
- [ ] Testes físicos no Redmi Note 13 / Android 15 / HyperOS 2.

## Privacidade e segurança
- Captura de tela, quando implementada, deverá permanecer no dispositivo.
- Não solicitar login, credenciais Roblox ou dados de conta para o motor local.
- Acessibilidade será opt-in, com explicação clara e controles de parar/fechar.
- Não iniciar automação sem ação explícita do usuário.
- As preferências atuais são apenas configuração: não indicam que os recursos automáticos já estejam implementados.
