# Secretaria Grilinho Falante

App de secretaria e administração do **Jardim Escola Clubinho Grilinho Falante**.
Funciona no navegador do computador, no celular (Android e iPhone) e como APK Android.

## O que o app faz

- **Painel**: alunos ativos, ocupação das turmas, valores recebidos e em atraso, presença do dia, aniversariantes e próximos eventos.
- **Alunos**: ficha completa (criança, matrícula, 2 responsáveis, endereço, saúde e alergias, autorizados a buscar, uso de imagem, valor e desconto da mensalidade).
- **Turmas**: segmento, turno, professora, capacidade e vagas livres.
- **Frequência**: chamada diária com P / F / J e relatório mensal (alerta abaixo de 75%).
- **Financeiro**: gera as mensalidades do mês, registra recebimentos, emite recibos, cobra pelo WhatsApp, controla entradas e saídas e mostra o saldo e a inadimplência.
- **Documentos**: declaração de matrícula, de frequência e de transferência, ficha cadastral, autorização de passeio, lista da turma, diário de frequência, relatório de inadimplência e resumo financeiro.
- **Comunicados e agenda**: avisos para as famílias (envio pelo WhatsApp) e calendário escolar.
- **Equipe**: cadastro de funcionários e folha estimada.
- **Notas e boletim** (1º ao 5º ano): notas por bimestre e matéria, média, situação e boletim impresso.
- **Relatório de desenvolvimento** (Creche e Pré-escola): por semestre, nos campos de experiência da BNCC.
- **Histórico escolar**: anos cursados (inclusive em outras escolas), médias, carga horária, frequência e resultado.
- **Contrato de matrícula**: preenchido com aluno, responsável, anuidade, parcelas, multa e juros.
- **PIX**: QR Code e "copia e cola" com o valor da mensalidade, também enviados na cobrança por WhatsApp.
- **Virada de ano letivo e rematrícula**: passa as turmas para a etapa seguinte, registra o ano no histórico e marca "Rematrícula pendente".
- **Funções**: Administradora, Secretaria e Professora (só as próprias turmas, sem financeiro).
- **Financeiro**: multa e juros automáticos nos atrasos, desconto de pontualidade, desconto para irmãos, recibo pelo WhatsApp e relatório anual.
- **Importar alunos** de planilha CSV (Alunos → Importar planilha; há planilha modelo).
- **Pré-matrícula online e lista de espera**: formulário público em `https://carlossandro.github.io/grilinho-secretaria/#inscricao`.
- **Censo Escolar**: campos do Educacenso na ficha do aluno, lista de pendências e planilha CSV.
- **Histórico de alterações**: quem criou, alterou ou excluiu cada registro (Configurações).
- **Lembrete de backup** no Painel quando passa de 7 dias sem baixar uma cópia.
- **Configurações**: dados da escola, chave PIX, valores padrão, backup e restauração.

## Onde ficam os dados

Com o Firebase configurado (passo a passo abaixo), **o site, o APK Android e o iPhone usam os mesmos dados**,
sincronizados na nuvem, com login por e-mail e senha. Sem internet, o app continua funcionando
e envia as alterações quando a conexão voltar.

Sem o Firebase configurado, cada aparelho guarda os próprios dados (use **Configurações → Baixar backup**).

A versão aberta pelo link do Claude tem dados próprios e **não** sincroniza com as outras.

## Configurar a sincronização (Firebase, gratuito) — faça uma vez

1. Acesse https://console.firebase.google.com com uma conta Google da escola e clique em **Criar projeto**
   (nome sugerido: `grilinho-secretaria`). O Google Analytics pode ficar desativado.
2. Menu **Criação → Authentication → Vamos começar → E-mail/senha → Ativar → Salvar**.
   Em **Authentication → Configurações → Modelos**, escolha o idioma **Português** para os e-mails de senha.
3. Menu **Criação → Firestore Database → Criar banco de dados**. Local: `southamerica-east1 (São Paulo)`.
   Modo: **produção**.
4. Na aba **Regras** do Firestore, apague o que estiver lá, cole todo o conteúdo do arquivo
   `firestore.rules` deste projeto e clique em **Publicar**.
5. Na engrenagem **Configurações do projeto → Geral → Seus apps**, clique no ícone **</>** (Web),
   dê um apelido (ex.: `secretaria`) e registre. Copie o bloco `firebaseConfig`.
6. Abra `www/firebase-config.js` e cole o bloco no lugar de `null`, como no exemplo do próprio arquivo.
   Envie a alteração para o GitHub: o site e o APK novos já saem conectados.
   (Alternativa sem mexer no código: em cada aparelho, **Configurações → Sincronizar com a nuvem** e cole o bloco.)
7. Abra o app. Na tela de entrada aparece **Primeira configuração**: crie a conta da administradora.
   Isso só aparece enquanto não existe administradora.
8. Se já havia dados num aparelho, entre nele e use **Configurações → Enviar dados deste aparelho para a nuvem**
   (ou **Restaurar de arquivo** com um backup).
9. Para a equipe: **Configurações → Pessoas com acesso → Dar acesso**. A pessoa recebe um e-mail
   para criar a própria senha (pode cair no spam).

### Limites do plano gratuito (Spark)

Por dia: 50.000 leituras e 20.000 gravações; 1 GiB de dados guardados. Para não gastar à toa,
o app carrega só os últimos 3 meses de mensalidades, lançamentos e frequência (mais as mensalidades
em aberto de qualquer data). Meses antigos são buscados quando escolhidos na tela.
Uma escola pequena fica bem abaixo dos limites. Se algum dia passar, o Firebase só para de aceitar
operações até o dia seguinte; não há cobrança sem você cadastrar um cartão.

### Segurança

> **Sempre que `firestore.rules` mudar, cole o arquivo de novo** em Firestore → Regras → Publicar.
> A versão 1.3 (pré-matrícula online e histórico de alterações) precisa das regras novas.

- Só e-mails liberados em **Pessoas com acesso** veem ou alteram os dados (regras em `firestore.rules`).
- Ao sair (**Sair**), o app apaga a cópia local dos dados naquele aparelho.
- A configuração `firebaseConfig` não é senha: ela identifica o projeto e pode ficar no código.

## Atualização automática do APK

Depois de instalado, o app Android se atualiza sozinho:

- **Mudanças no app** (telas, documentos, regras de negócio): ao abrir, o app baixa a versão nova do site em segundo plano.
  Aparece "Atualização pronta · Atualizar agora"; se a pessoa ignorar, a versão nova entra na próxima abertura.
  Se uma versão nova não abrir direito, o app volta sozinho para a anterior.
- **Mudanças na parte nativa** (ícone, impressão, permissões): aparece "Nova versão do aplicativo · Atualizar".
  O app baixa o APK e abre o instalador; basta confirmar. Na primeira vez o Android pede para permitir
  "instalar apps desconhecidos" para o Grilinho.

Para isso o APK precisa ser sempre assinado com a **mesma chave**. Ela fica em dois *secrets* do repositório
(Settings → Secrets and variables → Actions): `ANDROID_KEYSTORE_B64` (arquivo .jks em base64) e
`ANDROID_KEYSTORE_PASS` (senha). **Guarde uma cópia da chave**: sem ela não é possível atualizar os APKs já instalados.

## Gerar o APK (sem instalar nada no computador)

1. Crie um repositório no GitHub (pode ser privado) e envie todo o conteúdo desta pasta.
2. Abra a aba **Actions** do repositório. O fluxo **Publicar app (site + APK)** roda sozinho a cada envio
   (ou clique em *Run workflow*).
3. Quando terminar (cerca de 3 minutos), o APK mais recente fica sempre no mesmo endereço:
   https://github.com/carlossandro/grilinho-secretaria/releases/download/apk/Grilinho-Secretaria.apk
4. Passe o APK para o celular Android e toque nele. O Android vai pedir para permitir
   "instalar apps desconhecidos" — permita apenas para essa instalação.

## Gerar o APK no computador (alternativa)

Requer Node.js 20+ e Android Studio.

```bash
npm install
npx cap sync android
npx cap open android     # abre no Android Studio → Build → Build APK(s)
```

Ou pelo terminal: `npm run apk` (o APK fica em `android/app/build/outputs/apk/debug/`).

## Versão web e iPhone

iPhone e iPad **não instalam arquivos APK**. Para eles (e para o computador) use a versão web:

1. No repositório do GitHub vá em **Settings → Pages** e em *Source* escolha **GitHub Actions**.
2. O fluxo **Publicar app (site + APK)** publica a pasta `www` num endereço como
   `https://SEU-USUARIO.github.io/grilinho-secretaria/`.
3. No iPhone, abra esse endereço no **Safari → Compartilhar → Adicionar à Tela de Início**.
   No Android/Chrome: menu → **Instalar app**. No computador (Chrome/Edge): ícone de instalar na barra de endereço.

## Publicar na Play Store (opcional)

O APK gerado é de teste ("debug"), ótimo para uso interno. Para a Play Store é preciso gerar um
pacote assinado (`./gradlew bundleRelease` com uma chave de assinatura) e uma conta de desenvolvedor Google.

## Estrutura

```
www/                 app web (index.html, firebase-config.js, vendor/ com o SDK do Firebase, manifest e service worker)
firestore.rules      regras de segurança para colar no Firebase
android/             projeto Android (Capacitor) — já configurado
assets/              ícone e tela de abertura
.github/workflows/   geração automática do APK e do site
```

Ao alterar `www/index.html`, rode `npx cap sync android` (o fluxo do GitHub já faz isso).
