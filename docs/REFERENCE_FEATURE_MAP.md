# Referência de funcionalidades — Nova Bubble

Este documento registra uma análise funcional baseada na descrição pública do Asphalt Launcher e na gravação de demonstração enviada pelo usuário. O Nova Bubble deve ser uma implementação independente, sem copiar código, recursos proprietários, imagens ou ativos do aplicativo original.

Fontes de referência:
- https://www.asphaltlauncher.com/
- Gravação de demonstração enviada nesta conversa (20/12/2026).

## Fluxo e interface de referência
- Configuração inicial com três permissões/itens: exibir bolha sobre outros apps, manter execução e controle por acessibilidade.
- Dock flutuante compacto, preso à lateral da tela, com controles de iniciar/parar, configurações e fechar.
- Bolha/dock permanece visível durante o jogo e pode ser reposicionado.
- Seleção de macro/jogo (a referência pública destaca Fisch).
- Seleção da vara em modo automático (leitura do slot 1 da hotbar) ou manual, com confirmação do resultado e opção de perfil Default quando não há perfil próprio.
- Opção de equipar automaticamente a vara que está no slot 1 quando ela ainda não está na mão.
- Temporização de arremesso automática ou manual, com duração do toque e atraso de reinício configuráveis.
- Preferências independentes: auto shake, auto reel, auto cast, camera mode, auto equip rod, ignore minigames.
- Regras de comportamento por raridade de peixe.
- Recuperação quando a execução fica sem progresso por cerca de 10 segundos e retomada quando o usuário inicia manualmente ou no meio de uma fisgada.
- Captura de tela processada localmente no aparelho para localizar elementos de jogo.
- Indicadores visuais discretos de estado, como detecção da vara, progresso de captura e estado do minigame.

## Observações da gravação
- A demonstração mostra a bolha sobre o jogo e um pequeno painel vertical de ações.
- Durante o minigame, a automação acompanha visualmente a barra/área de pesca e a posição do indicador.
- A interface apresenta mensagens curtas de estado, como vara detectada, captura concluída e opção para arremessar novamente.
- O tutorial também mostra um indicador de sequência de capturas e um modo de manter a barra de pesca ativa em segundo plano.
- O fluxo de suporte solicita que o usuário envie voluntariamente o arquivo de depuração; isso não deve virar telemetria automática no NovaBubble.
- A gravação não permite confirmar detalhes internos do algoritmo nem todos os parâmetros; esses pontos não devem ser tratados como especificações exatas.

## Estado no Nova Bubble
- [x] Serviço de sobreposição e bolha inicial arrastável.
- [x] Serviço de Acessibilidade com reprodução de toques cadastrados manualmente.
- [x] Preferências Fisch persistidas localmente (auto shake/reel/cast, câmera, equipar vara, ignorar minigames, detecção de vara, tempo manual).
- [x] Editor básico de macros por coordenadas X/Y e intervalo.
- [x] Dock compacto expansível com iniciar/parar/Vara/Configurações/Fechar; iniciar e parar controlam a macro cadastrada.
- [x] Fluxo de captura MediaProjection com consentimento explícito; frames RGBA mantidos somente em memória local, sem gravação ou envio.
- [x] Análise visual inicial orientada pelas referências da barra de pesca: procura uma faixa horizontal clara na metade inferior, estima sua largura e mede pixels verdes/ciano como possível pista de progresso; também acompanha movimento geral/central. É apenas um candidato visual, ainda sem identificação confiável do marcador do peixe nem confirmação definitiva do minigame.
- [ ] Leitura/identificação da vara e confirmação do resultado; perfil Default e perfis personalizados.
- [ ] Temporização automática/manual do arremesso e ajuste de duração/atraso.
- [ ] Regras configuráveis por raridade e recuperação de travamentos após período sem progresso.
- [ ] Indicadores de estado e sequência de capturas.
- [ ] Testes físicos no Redmi Note 13 / Android 15 / HyperOS 2.

## Ordem recomendada de implementação
1. Melhorar a bolha atual para virar um dock compacto com ações reais e controles de parar sempre acessíveis.
2. Implementar captura de tela por MediaProjection, com autorização do Android e processamento somente local.
3. Calibrar a análise visual com as referências da barra de pesca: localizar faixa, marcador móvel e progresso, primeiro apenas indicando resultados sem executar toques.
4. Validar detecção em diferentes condições de brilho, escala e resolução; só depois conectar ações automáticas opcionais.
5. Implementar perfis de vara, temporização, regras por raridade e recuperação com limites de segurança.
6. Testar o dock e os controles no aparelho-alvo.

## Privacidade e segurança
- Captura de tela, quando implementada, deverá permanecer no dispositivo.
- Não solicitar login, credenciais Roblox ou dados de conta para o motor local.
- Acessibilidade será opt-in, com explicação clara e controles de parar/fechar.
- Não iniciar automação sem ação explícita do usuário.
- Preferências e opções visíveis não indicam que os recursos automáticos já estejam implementados.
- O usuário deve poder interromper a automação imediatamente; incluir limites para evitar toques repetidos ou execução inesperada.
