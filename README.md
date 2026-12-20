# Nova Bubble

Aplicativo Android independente de controle flutuante e macros.

## Recursos da primeira etapa
- Bolha flutuante arrastável.
- Serviço em primeiro plano enquanto a bolha estiver ativa.
- Tela para configurar permissões.
- Serviço de Acessibilidade opcional para reproduzir toques cadastrados manualmente.
- Macros simples salvas localmente.

## Compilar
Abra este repositório no Android Studio com JDK 17 e Android SDK 35. Aguarde a sincronização do Gradle e use **Build > Build APK(s)**.

## Primeiro uso
1. Instale e abra o app.
2. Conceda a permissão de sobreposição.
3. Ative Nova Bubble em Configurações > Acessibilidade.
4. Toque em **Iniciar bolha**.
5. Cadastre coordenadas X/Y e toque em **Reproduzir macro**.

A reprodução exige habilitação explícita do serviço de Acessibilidade. Use automação apenas onde for permitida.

## Limitações
Versão inicial de desenvolvimento, ainda não testada em aparelho físico. Gravação automática, editor visual avançado, importação/exportação e testes específicos do HyperOS 2 ainda serão desenvolvidos.
