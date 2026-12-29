# EduPlanner

Sistema web para estudantes organizarem a vida acadêmica em um só lugar: disciplinas, notas e faltas,
tarefas, planejamento da semana, cronômetro de estudo, anotações e metas.

> **No ar:** <https://eduplanner-br.onrender.com> (plano grátis: se estiver parado, a primeira abertura
> pode demorar alguns segundos).

## Em uma olhada

- **O que faz:** mostra o que estudar hoje, avisa de prazos e de faltas perto do limite, compara o tempo
  **planejado × estudado** e guarda anotações por disciplina. Funciona no celular e pode ser instalado como app (PWA).
- **Back-end:** Java 25 e Javalin, com páginas em Thymeleaf e acesso ao PostgreSQL por JDBC (pool HikariCP).
- **Segurança:** login com JWT, senhas com BCrypt, recuperação de senha por link de uso único, cabeçalhos de
  segurança (CSP, HSTS) e isolamento dos dados de cada pessoa no banco (RLS).
- **Banco:** migrações versionadas com Flyway.
- **Qualidade:** mais de 1.100 testes automatizados (JUnit, Mockito e testes de integração com Testcontainers),
  rodando no GitHub Actions a cada mudança.
- **Entrega:** Docker, publicado no Render.

### Como experimentar

- **Online:** crie uma conta em <https://eduplanner-br.onrender.com>.
- **No seu computador, já com dados de exemplo:** com o Docker ligado, rode `.\subir-demo.ps1` dentro de
  `sistema-academico` (veja [Demonstração com dados de exemplo](#demonstração-com-dados-de-exemplo)).

> Este repositório é uma **cópia pública** do projeto, mantida a partir do repositório de desenvolvimento
> (privado). O histórico de commits aqui começa na cópia.

## Origem e créditos

O EduPlanner **nasceu como um trabalho em equipe** na disciplina de **Programação Orientada a Objetos**,
no curso de Sistemas de Informação da **UFPB (Campus IV, Rio Tinto)**, em 2026. A primeira versão,
entregue na disciplina, foi desenvolvida por:

- Cybelle Martins dos Santos
- Maria Júlia Freitas
- Gleyse Kelly

**Depois da entrega, Cybelle decidiu continuar o projeto por conta própria** e seguir melhorando:
novas funcionalidades, testes, segurança e publicação online. Este repositório reúne essa continuação,
que parte da base criada pela equipe.

O repositório da entrega original pertence à turma e é privado. Este é uma cópia do projeto atual,
com um histórico novo.

## Tecnologias

- **Java** e **Javalin** (servidor web e rotas)
- **Thymeleaf** (páginas renderizadas no servidor)
- **PostgreSQL** com **HikariCP** (banco e conexões)
- **JWT** e **BCrypt** (autenticação e senhas)
- **JUnit 5** e **Mockito** (testes)
- **Docker** (`Dockerfile` e `docker-compose.yml`)

## Estrutura

```
sistema-academico/
├── src/main/java/      código da aplicação (camadas: controller, service, repository...)
├── src/main/resources/ páginas (templates), estilos, imagens e db/migration (Flyway)
├── src/test/java/      testes unitários e de integração
├── Dockerfile
├── docker-compose.yml
└── pom.xml
```

## Configuração

| Variável | Para que serve | Se não for definida |
|---|---|---|
| `JWT_SECRET` | Chave que assina os logins (tokens). Mínimo de 32 caracteres. | O sistema cria uma chave aleatória temporária e avisa no log. Os logins são perdidos a cada reinício. |
| `PORT` | Porta em que o servidor liga (de 1 a 65535). | Usa a porta `8080`. Um valor inválido impede o sistema de ligar. |
| `DB_URL` | Endereço do PostgreSQL. | `jdbc:postgresql://localhost:5433/eduplanner_test` (o banco do `docker-compose.yml`) |
| `DB_USER` | Usuário do banco. | `postgres` |
| `DB_PASSWORD` | Senha do banco. | `postgres` (valor só para desenvolvimento local) |
| `MAIL_HOST` | Servidor SMTP que envia os e-mails (recuperação de senha). | Sem ele, o envio de e-mail fica desligado e a recuperação de senha mostra "indisponível". |
| `MAIL_PORT` | Porta do servidor SMTP. | `587` |
| `MAIL_USER` / `MAIL_PASSWORD` | Usuário e senha do SMTP. | Sem usuário, não há autenticação (como no Mailpit). |
| `MAIL_FROM` | Endereço que aparece como remetente. | O `MAIL_USER`, se for um e-mail; senão, `nao-responda@eduplanner.local`. |
| `MAIL_STARTTLS` | Usar conexão criptografada (STARTTLS). | `true` |
| `ADMIN_EMAIL` | E-mail da conta que vê a tela "Relatos recebidos" e é avisada quando chega um relato do "Fale com a gente". | Ninguém vê a tela (os relatos ficam guardados no banco) |
| `APP_BASE_URL` | Endereço público do sistema, usado nos links dos e-mails (ex.: `https://meusite.com.br`). | O endereço do Render (`RENDER_EXTERNAL_URL`), se existir; senão `http://localhost:8080` |
| `LOG_LEVEL` | Nível dos logs: `INFO`, `DEBUG`, `WARN` ou `ERROR`. Use `DEBUG` só para investigar um problema. | `INFO` |
| `APP_TIMEZONE` | Fuso horário que define "que dia é hoje" (ex.: `America/Sao_Paulo`). Um nome inexistente impede o sistema de ligar. | `America/Recife` |
| `VAPID_PUBLIC_KEY` / `VAPID_PRIVATE_KEY` | Par de chaves que identifica este servidor para enviar **notificações no aparelho** (push). Veja [Notificações no aparelho](#notificações-no-aparelho-push). | Sem elas, o botão "Neste aparelho" avisa que ainda não foi configurado, e o resto do sistema funciona normal. |
| `VAPID_SUBJECT` | Contato de quem opera o servidor: `mailto:voce@exemplo.com` ou `https://seu-site`. | `mailto:nao-responda@eduplanner.local` |
| `AVISOS_HORA` | Hora do dia (0 a 23, no fuso do `APP_TIMEZONE`) a partir da qual o aviso diário por notificação pode sair. Valor inválido impede o sistema de ligar. | `8` |

Em produção, defina sempre `JWT_SECRET` com um valor longo e secreto, e nunca o escreva no código
nem no repositório. Uma chave com menos de 32 caracteres faz o sistema se recusar a ligar.

## Como rodar

Pré-requisitos: **JDK 25** e **Docker**. O Maven não precisa estar instalado: use `./mvnw` (Linux/macOS) ou
`mvnw.cmd` (Windows) no lugar de `mvn` em todos os comandos abaixo; ele baixa a versão certa sozinho.

```bash
# 1. Subir o banco PostgreSQL (porta 5433, aceita conexões só deste computador)
cd sistema-academico
docker compose up -d

# 2. Gerar o executável
./mvnw -DskipTests package

# 3. Ligar o sistema (porta 8080, ou defina PORT)
java -jar target/app.jar
```

Com o sistema no ar, as páginas ficam em `http://localhost:8080` e a API em `http://localhost:8080/api`.

### Demonstração com dados de exemplo

Para conhecer o sistema sem digitar nada, no PowerShell, dentro de `sistema-academico` (com o Docker Desktop
ligado):

```powershell
.\subir-demo.ps1
```

O script liga um banco **descartável** (container `eduplanner-demo-db`, porta 5498, que aceita conexões só deste
computador, separado do banco de desenvolvimento), compila e sobe o sistema na porta **8124**, cria a conta `demo@exemplo.com` (senha `Senha@123`)
e carrega `dados-de-exemplo.sql`: disciplinas (com faltas permitidas), tarefas, eventos, atividades planejadas,
sessões do cronômetro, metas e anotações. `-SemCompilar` pula a compilação. Para derrubar tudo: `.\parar-demo.ps1`.

O SQL também pode ser usado à mão numa conta de teste (veja o cabeçalho do arquivo). Ele **recusa** rodar em conta
que já tenha disciplinas, para nunca misturar exemplo com dados reais.

### Recuperação de senha por e-mail

Na tela "Esqueci minha senha", a pessoa informa o e-mail e recebe um link para criar uma senha nova.

- O link vale **30 minutos** e só pode ser usado **uma vez**. Pedir um novo link invalida o anterior.
- No máximo **3 pedidos por hora** por conta.
- A resposta da tela é **sempre a mesma**, exista a conta ou não, para ninguém descobrir quais e-mails
  estão cadastrados.
- No banco fica só o **hash** do token (SHA-256), nunca o token. Quem ler a tabela não monta um link.
- Os links usam sempre o `APP_BASE_URL` da configuração, nunca o endereço que veio na requisição.

**Para testar sem e-mail de verdade**, o `docker-compose.yml` traz o **Mailpit**, uma caixa de correio de
mentira. Ligue o sistema apontando para ele e abra `http://localhost:8025` para ver os e-mails:

```bash
docker compose up -d
MAIL_HOST=localhost MAIL_PORT=1025 MAIL_STARTTLS=false java -jar target/app.jar
```

**Em produção**, use um serviço de e-mail de verdade (por exemplo, Gmail com "senha de aplicativo", Brevo ou
Resend) e informe as credenciais **somente por variáveis de ambiente**. Nunca as escreva no código nem as
envie ao repositório.

### Notificações no aparelho (push)

Em **Configurações > Notificações > Neste aparelho**, a pessoa ativa as notificações do navegador. Depois
disso o servidor consegue mandar uma notificação que aparece no canto da tela **mesmo com o site fechado**
(o navegador só precisa estar aberto). Há o botão **Enviar teste** e o **aviso diário automático** (abaixo).

**Ligar (uma vez):**

```bash
# 1. gerar o par de chaves (rode depois de montar o .jar)
java -cp target/app.jar br.com.sistemaacademico.push.GeradorDeChavesVapid
```

2. Copie as duas linhas (`VAPID_PUBLIC_KEY=...` e `VAPID_PRIVATE_KEY=...`) para as variáveis de ambiente do
   projeto (no IntelliJ: *Run > Edit Configurations > Environment variables*) e reinicie o sistema.
3. A chave **privada é segredo**: não vai para o Git. Se ela mudar, quem já tinha ativado precisa ativar de novo.

**Como funciona, em resumo:** o navegador entrega ao servidor um "endereço" do aparelho e duas chaves
(tabela `push_assinaturas`, migração `V10`). O servidor assina o envio com a chave privada e criptografa a
mensagem para aquele aparelho (padrão `aes128gcm`, aceito por todos os navegadores). Um service worker
(`/sw.js`) mostra a notificação e abre a tela certa ao clicar.

**Aviso diário automático:** com as chaves configuradas, o sistema acorda a cada 10 minutos e, uma vez por
dia, depois da `AVISOS_HORA`, manda a cada pessoa que ativou o push **uma** notificação com o que o sino
mostraria: tarefas atrasadas ou que vencem em até 3 dias e eventos de hoje e de amanhã (o resumo da semana só
nas segundas). Só avisa do que a pessoa ligou em Configurações, e não manda nada se não houver o que avisar.

- **Não repete:** o envio do dia fica registrado no banco (tabela `push_envios`, migração `V11`), então vale
  mesmo se o sistema reiniciar. Se nenhum aparelho receber, tenta de novo no ciclo seguinte, até 3 vezes no dia.
- **Se o sistema ligar depois da hora** (por exemplo, às 10h), o aviso do dia sai logo no primeiro ciclo.
- Um erro com uma pessoa não impede as outras, e um erro no ciclo nunca derruba o agendador.

**Requisitos e limites:**

- Em `localhost` funciona direto. Na internet exige **HTTPS**.
- Para chegar com o navegador fechado, o **servidor precisa estar ligado** na hora do envio.
- No iPhone só funciona se o site for adicionado à tela inicial. No Android e no computador, funciona normal.
- Se a pessoa bloquear as notificações no navegador, a tela explica como liberar.

**Segurança:** o servidor só aceita endereços HTTPS dos serviços de push conhecidos (Google, Firefox, Apple e
Windows), porque é ele quem faz o envio; sem essa lista alguém poderia fazê-lo chamar sites à escolha dele
(SSRF). O link da notificação só abre páginas do próprio sistema. Nada do aparelho nem do conteúdo vai para o log.

### Comece por aqui

No painel inicial, quem está começando vê três passos com botão: **cadastrar disciplinas**, **adicionar uma tarefa
com prazo** e **planejar quando vai estudar**. Cada um vira "Feito" quando a pessoa faz; com os três, o bloco some.
Não há nada gravado para isso: o sistema olha o que a pessoa já tem.

### Tela da disciplina

Na lista de **Disciplinas**, o nome de cada uma leva à sua própria tela (`/disciplinas/{id}`). Dali dá para
**lançar notas**, criar uma **tarefa** ou **anotação** já ligada à disciplina e marcar **faltas** (+/−), voltando
sempre para a mesma tela. Ela junta: média, frequência, faltas (com a situação) e o tempo estudado na semana; as
**notas** de cada avaliação; as **tarefas** pendentes (da entrega mais próxima para a mais distante) e quantas já
foram concluídas; as próximas **provas e eventos** (até 5); as últimas **anotações** (até 5, que dá para abrir,
ler por inteiro, editar e excluir ali mesmo); e as **metas** de tempo e de quantidade ligadas a ela. Disciplina de
outra pessoa dá "não encontrada".

Para as provas aparecerem ali, o **evento** passou a ter uma **disciplina opcional** (campo na janela de evento do
Planejamento e `disciplinaId` na API de eventos). A disciplina precisa ser da própria pessoa; apagar a disciplina
mantém o evento, só sem disciplina. Coluna `eventos.disciplina_id`, migração V19.

### Notas por avaliação

A cada prova ou trabalho dá para lançar uma nota, pelo botão **Lançar nota** na lista de Disciplinas ou na tela
da disciplina. Cada nota tem o nome da avaliação (até 60 letras) e o valor, de 0 a 10, com até duas casas (aceita
vírgula). Quando a disciplina tem notas, a **média é calculada pelo sistema** (média simples) no lugar do valor
digitado. Cada disciplina aceita até 30 notas. Tabela `notas`, migração V23.

### Anotações em cadernos

A tela **Anotações** é dividida em cadernos: **Todas**, um para cada disciplina e **Soltas** (sem disciplina),
com a quantidade de cada um. A **busca** procura no título e no texto do caderno aberto e ignora acentos
("calculo" acha "Cálculo"). Uma anotação criada dentro de um caderno de disciplina já vem com ela escolhida.

Cada disciplina tem uma **cor**, usada no caderno e nos cartões: a pessoa escolhe entre seis no cadastro ou na
edição da disciplina; em **Automática**, o sistema define. Coluna `disciplinas.cor`, migração V24.

### Progresso (com o que era dos Relatórios)

A tela **Progresso** reúne tudo em um lugar: tempo de estudo (planejado contra o que o Cronômetro mediu), a
conclusão das tarefas (%), as **metas de tempo** da semana, as **metas de quantidade** e o **desempenho por disciplina** (média, frequência
e o acompanhamento das faltas permitidas), em **barras** e com link para a tela de cada disciplina (a tabela
completa fica só em Disciplinas, sem repetir aqui). A antiga tela Relatórios saiu do menu: `/relatorios` leva para o
Progresso. O cartão **Conclusão das tarefas** é o percentual de tarefas concluídas; as metas não entram na conta porque têm
seções próprias.

### Metas de tempo

A tela **Metas** mede metas de **tempo por semana** (ex.: 10h no geral, ou 4h de Cálculo). O estudado não é
digitado: é a soma das sessões **encerradas** do Cronômetro que começaram na semana (segunda a domingo). A meta
geral soma todo o estudo; a de disciplina, só o daquela disciplina. Cada pessoa tem uma meta geral e uma por
disciplina, de 30 minutos a 168 horas (tabela `metas_de_tempo`, migração V16).

### Metas de quantidade

Também na tela **Metas**: metas como "ler 100 páginas do livro" ou "resolver 50 exercícios". Cada meta tem um
título, uma **unidade em texto livre** (páginas, exercícios, capítulos...) e a quantidade (1 a 1.000.000). **Prazo e
disciplina são opcionais** (apagar a disciplina não apaga a meta: ela só fica sem disciplina). A pessoa vai somando o
que já fez com os botões **+** e **−** (de 1 em 1) ou digitando um valor, como `+20` ou `-5`; o feito nunca fica
abaixo de zero, e passar da meta é permitido (a barra para em 100%). A soma é feita numa só instrução do banco, então
dois cliques rápidos não se perdem. Meta com prazo vencido e não cumprida ganha o selo "Atrasada". Tabela
`metas_de_quantidade`, migração V18.

As **metas antigas** (com % manual) foram copiadas pela V18 para metas de quantidade em "%" (40% vira "40 de 100 %")
e a tabela `metas` ficou intacta no banco, sem uso. A tela "Metas antigas" e as rotas de criar, editar e excluir
delas saíram.

**No painel:** o cartão **Minhas metas** mostra até 3 metas ainda não cumpridas, de tempo e de quantidade: primeiro as
atrasadas, depois as de prazo mais próximo, as de tempo da semana e as sem prazo. É só para olhar; somar e editar ficam
na tela Metas.

### Planejamento semanal

A tela **Planejamento** (menu, entre Tarefas e Anotações) mostra a semana de segunda a domingo: uma faixa com os
sete dias (cada um com "x de y" feitas e uma barrinha), o dia escolhido em detalhe e, ao lado, o resumo da
semana (feitas, horas planejadas e tempo por disciplina). As setas passam de semana e "Esta semana" volta para
hoje.

- **Atividade planejada** é diferente de tarefa: a tarefa tem prazo de entrega; a atividade diz **quando** você
  vai trabalhar. Marcar uma atividade como feita **não** conclui nenhuma tarefa.
- **Eventos da Agenda** (provas, seminários, entregas...) aparecem no dia deles, em ordem de hora, e são
  criados, editados e excluídos ali mesmo. A antiga tela Agenda saiu do menu: o endereço `/eventos` leva para o
  Planejamento, e os eventos e a API `/api/eventos` continuam os mesmos.
- Cada atividade tem título, dia, disciplina, horário e duração (os dois últimos são opcionais). Para **passar a
  atividade para outro dia** (por exemplo, a que ficou sem fazer), use o botão de calendário no cartão: a janela
  tem os atalhos **Hoje**, **Amanhã** e **Próxima segunda** e um campo para escolher qualquer data. Não dá para
  mandar para um dia que já passou. Também dá para trocar o campo "Dia" ao editar.
- Marcar como feita acontece na hora, sem recarregar a página (o navegador pede JSON; sem JavaScript, o
  formulário comum faz o mesmo e volta para a tela).
- O endereço guarda onde você está: `/planejamento?semana=2026-11-16&dia=2026-11-18`. Datas inválidas não dão
  erro: a tela cai na semana de hoje.
- **Etapas:** dentro de cada atividade há uma mini-lista (ex.: "Ler o capítulo", "Fazer 5 exercícios",
  "Revisar", até 20 etapas). A atividade mostra "2 de 3 etapas" e o bloco abre e fecha. Marcar uma etapa
  acontece na hora, sem recarregar; marcar **todas não conclui a atividade** (quem decide é você).
- **Setas de subir e descer:** reordenam as atividades **sem horário** do dia. As que têm horário seguem
  sempre o relógio.
- **Copiar semana anterior:** repete na semana que você está vendo as atividades da semana passada (mesma
  disciplina, horário, duração e etapas desmarcadas), no mesmo dia da semana, nunca como "feita". Dias que já
  passaram são pulados e o que já existe igual não é repetido (apertar duas vezes não duplica); a tela avisa
  o resultado, ex.: "3 atividades copiadas. 1 pulada porque o dia já passou."
- Cada pessoa só vê e mexe nas **próprias** atividades e etapas; a de outra pessoa responde "não encontrada"
  (`404`).
- **Tarefas e Planejamento trabalham juntos.** A **tarefa** é a entrega com prazo ("entregar o trabalho até sexta");
  a **atividade** é o dia em que você vai trabalhar nela. Na tela **Tarefas**, o botão **Planejar** abre uma janela
  (dia, horário e duração) e cria a atividade **ligada à tarefa** (ela herda a disciplina; a tarefa continua com o
  mesmo prazo, e dá para planejar a mesma tarefa em mais de um dia). A lista de tarefas mostra "Planejada para
  18/11". No **Planejamento**, os prazos das tarefas pendentes aparecem no dia da entrega (alta prioridade primeiro,
  com um aviso quando estão atrasadas e um botão **Planejar**), com um marcador na faixa dos dias; a atividade
  mostra de qual tarefa veio ("Tarefa · entrega 20/11"). Só dá para planejar tarefa **sua** e **ainda pendente**.
  Marcar a atividade como feita **não** conclui a tarefa, e apagar a tarefa mantém a atividade (sem a ligação).
  Copiar a semana anterior copia as atividades como atividades comuns, sem ligar à tarefa.
- Banco: tabelas `atividades_planejadas` (migração `V12`) e `atividade_etapas` (migração `V13`), com travas no
  próprio PostgreSQL (título não vazio, duração de 1 a 1440 minutos, "feita" sempre com data de conclusão).
  Apagar uma atividade apaga as etapas dela.

| Método | Rota | O que faz |
|---|---|---|
| GET | `/planejamento` | A tela (`?semana=AAAA-MM-DD&dia=AAAA-MM-DD`) |
| POST | `/planejamento/atividades` | Cria uma atividade (com `tarefaId`, já ligada a uma tarefa: é o "Planejar") |
| POST | `/planejamento/atividades/{id}/editar` | Altera (inclusive o dia) |
| POST | `/planejamento/atividades/{id}/concluir` | Marca ou desmarca como feita (`feita=true/false`; devolve JSON se pedido) |
| POST | `/planejamento/atividades/{id}/excluir` | Exclui |
| POST | `/planejamento/atividades/{id}/mover` | Sobe ou desce uma atividade sem horário (`direcao=subir/descer`) |
| POST | `/planejamento/atividades/{id}/etapas` | Acrescenta uma etapa (`titulo`) |
| POST | `/planejamento/etapas/{id}/concluir` | Marca ou desmarca a etapa (`feita=true/false`; devolve JSON se pedido) |
| POST | `/planejamento/etapas/{id}/excluir` | Exclui a etapa |
| POST | `/planejamento/copiar-semana` | Copia a semana anterior para a semana de `semana=AAAA-MM-DD` |

### Cronômetro de estudo

A tela **Cronômetro** (menu "Acompanhamento") mede o tempo de estudo, com três modos:

- **Livre:** conta para cima, até você encerrar.
- **Regressiva:** você escolhe os minutos (1 a 720) e ela conta para baixo.
- **Pomodoro:** blocos de foco e pausa que se repetem (você escolhe os minutos; padrão 25 de foco e 5 de pausa).
  As pausas **não** contam como tempo estudado.

Dá para **pausar e continuar**, e a sessão pode ter uma disciplina. A tela mostra o total estudado hoje e as
sessões de hoje. Ao fim de uma fase ou da regressiva, a página toca um aviso curto e mostra uma notificação do
navegador (o som tem um botão para silenciar; o navegador pode exigir um clique na página antes de deixar tocar).

- **Quem guarda o tempo é o servidor**, não o navegador: ele grava a hora em que o relógio foi ligado e faz a conta.
  Por isso fechar a aba, atualizar a página ou abrir em outro aparelho não perde nada. A página só faz o relógio
  andar e, ao voltar para a aba e de minuto em minuto, pergunta a hora certa ao servidor (`GET /cronometro/estado`).
- **Um cronômetro por vez** por pessoa, garantido pelo próprio PostgreSQL (índice único), mesmo que dois pedidos
  cheguem ao mesmo tempo.
- Uma **regressiva que acaba com você fora** é encerrada sozinha, no instante certo, e já aparece no histórico.
  Um relógio esquecido ligado é encerrado em 12 horas.
- Encerrar com **menos de 1 minuto** de estudo não guarda a sessão (evita sujar o histórico com um clique sem querer).
- Pausar duas vezes seguidas não soma duas vezes: a troca de estado só acontece se a sessão estiver no estado certo.
- Banco: tabela `sessoes_estudo` (migração `V14`), com travas no PostgreSQL (modo e configuração coerentes,
  tempos dentro das faixas). Apagar a disciplina mantém a sessão; apagar a conta apaga as sessões.

**Estudar a partir de uma atividade do Planejamento.** Cada atividade pendente tem o botão **"Começar a
estudar"**, que abre o Cronômetro já com a atividade e a disciplina dela escolhidas (se a atividade tem duração,
já vem a Regressiva com esse tempo; senão, o Livre). A sessão guarda a que atividade pertence
(coluna `atividade_id`, migração `V15`):

- Enquanto estuda, a tela mostra "Estudando: título". Ao encerrar, você decide: **"Encerrar e concluir a
  atividade"** marca a atividade como feita; **"Encerrar e deixar pendente"** só guarda o tempo.
- Uma regressiva que acaba **sozinha** (com a página fechada) **nunca conclui** a atividade: ela só ganha o tempo
  estudado. Quem decide se está pronta é você.
- No Planejamento, a atividade mostra **quanto você já estudou nela** ("estudou 25min"), somando as sessões
  encerradas. O histórico do Cronômetro mostra a atividade de cada sessão.
- Se pedir para concluir mas a sessão foi curta demais para guardar (menos de 1 minuto), a atividade é concluída
  mesmo assim: foi um pedido seu.
- Só atividade **da própria pessoa** e **ainda pendente** pode ser estudada. Apagar a atividade mantém as
  sessões no histórico, só sem o vínculo.

| Método | Rota | O que faz |
|---|---|---|
| GET | `/cronometro` | A tela |
| GET | `/cronometro/estado` | O estado de agora em JSON (para a página acertar o relógio) |
| GET | `/cronometro?atividade={id}` | A tela já preenchida para estudar aquela atividade ("Começar a estudar") |
| POST | `/cronometro/iniciar` | Liga (`modo=LIVRE/REGRESSIVA/POMODORO`, `minutos`, `foco`, `pausa`, `disciplinaId`, `atividadeId`) |
| POST | `/cronometro/pausar` · `/cronometro/retomar` | Para e liga o relógio |
| POST | `/cronometro/finalizar` | Encerra e guarda a sessão (`concluir=true` também conclui a atividade ligada) |

**Pomodoro:** os atalhos **25 / 5**, **50 / 10** e **52 / 17** preenchem foco e pausa com um toque. A **pausa longa**
(opcional, 15 min por padrão) substitui a pausa curta a cada 4 ciclos; em branco, o Pomodoro fica sem ela.

**Corrigir e excluir sessões:** para quem esquece o cronômetro ligado, cada sessão dos **últimos 7 dias** (hoje e os
dias anteriores, na própria tela) pode ser corrigida ou excluída. A correção só **diminui** o tempo (não dá para
inventar estudo) e permite trocar a disciplina; excluir pede confirmação. Progresso e metas acompanham.

### Tempo de estudo (tela Progresso)

A tela **Progresso** ganhou, no topo, a seção **Tempo de estudo**: o que você **planejou** estudar contra o que o
cronômetro **mediu**.

- **Quatro cartões de resumo** (da semana escolhida, com setas para navegar e "Esta semana"): tempo planejado,
  tempo estudado, a porcentagem **cumprida** (pode passar de 100%; a barra para em 100) e a **constância**.
- **Constância:** em quantos dos 7 dias da semana houve estudo (uma bolinha por dia, cheia quando você estudou) e a
  **sequência atual** de dias seguidos. Hoje ainda sem estudo **não** quebra a sequência (ela só zera se ontem
  também ficou em branco).
- **Dia a dia** e **Últimas 8 semanas** são gráficos de **colunas**: a **caixa tracejada é o planejado** e a
  **parte cheia é o estudado** (dá para ver de relance quanto da caixa você encheu, e a parte cheia passa da caixa
  quando você estuda mais do que planejou). Embaixo de cada coluna ficam o estudado e "de X" planejado, e à esquerda
  há uma régua com valores redondos (0, 1h, 2h...). Cada semana do gráfico de 8 semanas leva à sua semana.
- **Por disciplina:** quanto você estudou em cada matéria na semana (a mesma disciplina tem sempre a mesma cor).

Como as contas são feitas (para não haver surpresa):

- **Planejado** = soma da duração das atividades do Planejamento. Atividade **sem duração não entra**.
- **Estudado** = soma do tempo das sessões do cronômetro **já encerradas**, no dia em que a sessão **começou**
  (no fuso do sistema; uma sessão que atravessa a meia-noite conta inteira no dia do início). As pausas do Pomodoro
  não contam, e uma sessão ainda em andamento só entra depois de encerrada.
- A tela só **lê**: nada é gravado, não há tabela nova, e cada pessoa vê só o que é dela.
- A semana vem no endereço (`/progresso?semana=2026-11-16`); data inválida mostra a semana de hoje.

### Banco de dados e migrações

O banco é preparado **sozinho** quando o sistema liga, pelo [Flyway](https://flywaydb.org). Os scripts
ficam em `src/main/resources/db/migration`, numerados (`V1__estrutura_inicial.sql`, `V2__...sql`) e
executados em ordem.

- **Banco vazio:** recebe todas as tabelas. Não é preciso rodar nenhum SQL à mão.
- **Banco que já existia** (criado antes do Flyway): o sistema só marca a versão 1 como já aplicada e não
  mexe nas tabelas nem nos dados.
- **Regra de ouro:** nunca edite uma migração que já foi aplicada. Qualquer mudança no banco vira um
  arquivo novo, `V<próximo número>__descricao.sql`.

Se uma migração falhar, o sistema não liga.

**Regras de integridade no banco (V4).** Além de o Java validar tudo antes de gravar, o próprio PostgreSQL
recusa valores inválidos (`CHECK`): prioridade e status de tarefas, status e faixas das disciplinas (carga
horária de 1 a 500, aulas de 1 a 300, média de 0 a 10, faltas não negativas) e a categoria dos eventos. É a
"última barreira": se um bug ou uma alteração manual tentar gravar um valor inválido, o banco diz não. Se um
banco já existente tiver uma linha que viole alguma regra, a migração falha de propósito e o sistema não liga,
em vez de esconder o dado ruim.

**Sem CPF.** O sistema não pede nem guarda CPF: a migração V22 apagou a coluna (e os valores que havia).

**E-mail único.** A garantia final é da restrição `UNIQUE` do banco. Quando duas pessoas tentam o mesmo
cadastro ao mesmo tempo, uma vence e as outras recebem `409`, e não um erro interno.

### Testes

```bash
# Todos os testes: unitários, de banco e de integração da API.
# É preciso o Docker ligado; sem ele, os que dependem dele são ignorados.
./mvnw test

# Só os testes de integração da API
./mvnw test -Dtest='*IT'
```

**Testes automáticos no GitHub (CI).** O arquivo `.github/workflows/testes.yml` roda `./mvnw test` sozinho, num
computador do GitHub (Java 25 e Docker já incluídos), a cada Pull Request e a cada envio para a `main`. O
resultado aparece no próprio PR: verde se tudo passou, vermelho se algo falhou (e os relatórios ficam
disponíveis para baixar). Você não precisa configurar nada para isso funcionar.

Os testes de integração **sobem sozinhos** o ambiente de que precisam: um PostgreSQL descartável
(Testcontainers) e o sistema de verdade, num processo separado (o log fica em
`target/api-de-integracao.log`). Eles não tocam no seu banco de desenvolvimento. Para testar um sistema que já
está no ar, informe o endereço: `./mvnw test -Dtest='*IT' -Dapi.base.url=http://localhost:8080` (nesse caso eles
criam usuários de teste nesse banco).

As versões das bibliotecas são fixadas no `pom.xml`. O Javalin está na linha 7.x, que usa o Jetty 12.

## API REST

Além das páginas, o sistema oferece uma API REST em JSON. Os exemplos abaixo foram executados contra o
sistema real. Nos comandos, use `curl` (no Windows, `curl.exe`).

### Como usar, passo a passo

**1. Cadastrar um usuário** (a senha precisa ter 8 ou mais caracteres, com maiúscula, minúscula, número e
caractere especial, sem espaços):

```bash
curl -X POST http://localhost:8080/usuarios \
  -H "Content-Type: application/json" \
  -d '{"nome":"Maria Souza","email":"maria@exemplo.com","senha":"Senha@123"}'
```

```json
{ "id": 119, "nome": "Maria Souza", "email": "maria@exemplo.com", "ativo": true }
```

**2. Fazer login e guardar o token** (ele vale por 24 horas):

```bash
curl -X POST http://localhost:8080/api/login \
  -H "Content-Type: application/json" \
  -d '{"email":"maria@exemplo.com","senha":"Senha@123"}'
```

```json
{ "token": "<TOKEN>", "usuarioId": 119, "nome": "Maria Souza" }
```

**3. Usar o token** no cabeçalho `Authorization` de todas as chamadas em `/api/...`:

```bash
curl -X POST http://localhost:8080/api/disciplinas \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"nome":"Programação Orientada a Objetos","professor":"Prof. Silva","cargaHoraria":60,"totalAulas":30,"status":"EM_ANDAMENTO","media":8.5}'
```

```json
{
  "id": 20, "nome": "Programação Orientada a Objetos", "professor": "Prof. Silva",
  "cargaHoraria": 60, "totalAulas": 30, "faltas": 0, "percentualFrequencia": 100.0,
  "status": "EM_ANDAMENTO", "media": 8.5
}
```

Cada usuário enxerga apenas os **próprios** dados.

### Endpoints

| Método | Rota | O que faz |
|---|---|---|
| GET | `/ping` | Verifica se o sistema está no ar (público) |
| GET | `/saude` | Verifica se o sistema **e o banco** respondem: `200` ou `503` (público, sem detalhes internos). Serve para o Docker e para serviços de hospedagem |
| POST | `/usuarios` | Cadastra um usuário (público) |
| POST | `/api/login` | Faz login e devolve o token (público) |
| GET · PUT · DELETE | `/usuarios/perfil` | Consulta, altera e desativa o próprio perfil |
| PATCH | `/usuarios/perfil/senha` | Altera a própria senha |
| PUT | `/usuarios/perfil/tema` | Troca a cor do sistema da própria conta (`{"temaCor": "rosa"}`) |
| PUT | `/usuarios/perfil/modo` | Troca o modo claro/escuro da própria conta (`{"temaModo": "escuro"}`) |
| GET | `/push/estado` | Diz se o push está configurado, a chave pública e quantos aparelhos a conta tem (exige login) |
| POST | `/push/inscrever` · `/push/cancelar` · `/push/teste` | Ativa, desativa e testa a notificação no aparelho (exige login; `503` se o servidor não tem as chaves) |
| GET · POST | `/api/disciplinas` | Lista e cadastra disciplinas |
| GET · PUT · DELETE | `/api/disciplinas/{id}` | Consulta, altera e exclui uma disciplina |
| PATCH | `/api/disciplinas/{id}/faltas` | Atualiza as faltas (`{"faltas": 2}`) e recalcula a frequência |
| GET | `/api/disciplinas/dashboard` | Resumo: totais, média geral e frequência média |
| GET · POST | `/api/tarefas` | Lista e cadastra tarefas |
| GET | `/api/disciplinas/{id}/tarefas` | Lista as tarefas de uma disciplina |
| GET · PUT · DELETE | `/api/tarefas/{id}` | Consulta, altera e exclui uma tarefa |
| GET · POST | `/api/eventos` | Lista e cadastra eventos |
| GET | `/api/eventos/semana` | Eventos da semana |
| GET · PUT · DELETE | `/api/eventos/{id}` | Consulta, altera e exclui um evento |
| GET · POST | `/api/anotacoes` | Lista e cadastra anotações |
| GET | `/api/disciplinas/{id}/anotacoes` | Lista as anotações de uma disciplina |
| GET · PUT · DELETE | `/api/anotacoes/{id}` | Consulta, altera e exclui uma anotação |
| GET | `/api/metas` | Lista as metas de quantidade da pessoa (criar, somar e editar são pela tela Metas) |

### Campos de cada recurso

| Recurso | Campos enviados | Valores aceitos |
|---|---|---|
| Disciplina | `nome`, `professor`, `cargaHoraria`, `totalAulas`, `status`, `media`, `faltasPermitidas` (opcional), `cor` (opcional) | `status`: `EM_ANDAMENTO`, `CONCLUIDA` · `cor`: de `0` a `5` |
| Tarefa | `titulo`, `descricao`, `dataEntrega`, `prioridade`, `status`, `disciplinaId` | `prioridade`: `BAIXA`, `MEDIA`, `ALTA` · `status`: `PENDENTE`, `EM_ANDAMENTO`, `CONCLUIDA` (`ATRASADA` aparece nas respostas, mas é calculada; se enviada, é gravada como `PENDENTE`) · `dataEntrega`: `2027-03-15` |
| Evento | `titulo`, `descricao`, `categoria`, `dataEvento`, `disciplinaId` (opcional) | `categoria`: `PROVA`, `TRABALHO`, `SEMINARIO`, `ENTREGA`, `LEMBRETE`, `OUTRO` · `dataEvento`: `2027-03-20T14:00:00` (não pode ser no passado) |
| Anotação | `titulo`, `conteudo`, `disciplinaId` | |
| Meta | `titulo`, `descricao`, `progresso`, `prazo` | `prazo`: `2027-06-30` |

### Respostas e erros

Sucesso: `200` (consulta e alteração), `201` (cadastro) e `204` (exclusão, sem corpo).
Os erros trazem sempre o mesmo formato:

```json
{ "mensagem": "Nome da disciplina é obrigatório.", "status": 400, "erro": "Erro de validação" }
```

| Código | Quando acontece |
|---|---|
| `400` | Dados inválidos (por exemplo, nome vazio, total de aulas menor que as faltas, ou nova data de evento no passado) |
| `401` | Token ausente, inválido ou expirado, ou e-mail e senha incorretos no login |
| `403` | Pedido que altera dados vindo de outro site (proteção contra CSRF) |
| `404` | O recurso não existe **ou pertence a outra pessoa** (por exemplo, `GET /api/disciplinas/999999`) |
| `429` | Muitas tentativas de login erradas; espere o tempo do cabeçalho `Retry-After` |
| `409` | Conflito: e-mail já cadastrado, inclusive quando duas pessoas tentam o mesmo cadastro ao mesmo tempo |

### Segurança do login

- **Um token deixa de valer na hora** quando a conta é desativada ou quando a senha é trocada (pelo perfil
  ou pelo link do e-mail). O sistema confere isso no banco a cada pedido. Quem tinha um token antigo recebe
  `401` e precisa entrar de novo.
- **Quem navega pelo site** e tem a sessão encerrada volta para a tela de login com um aviso. Quem usa a API
  recebe o `401` em JSON.
- **O login responde igual** para e-mail desconhecido, senha errada e conta desativada: a mesma mensagem
  ("Email ou senha inválidos.") e praticamente o mesmo tempo, para ninguém descobrir quais contas existem.
  O motivo real aparece só no log do servidor, sem o e-mail digitado.
- **Senhas** têm de 8 a **72 bytes** (cerca de 72 caracteres; letras com acento ocupam 2 bytes). O limite é o
  do BCrypt, que ignora o que passa disso. Senha acima do limite recebe `400` com uma mensagem clara.

### Formatos e regras de negócio

- **Datas** vão e voltam como texto ISO: `"2027-03-15"` (tarefas e metas) e `"2027-03-20T14:00:00"` (eventos).
- **A média** da disciplina sempre vem com 2 casas decimais (`8.50`). Se a disciplina tem notas lançadas, o
  `PUT` não troca a média: vale a calculada pelas notas.
- **Cor da disciplina** (`cor`, opcional): sem ela, a cor é automática. Como o `PUT` substitui tudo, omitir o
  campo volta para a automática.
- **Faltas** nunca passam do total de aulas: reduzir o total de aulas abaixo das faltas já registradas
  recebe `400` (o banco também recusa).
- **Faltas permitidas** (`faltasPermitidas`, opcional): o limite de faltas da disciplina, informado por quem usa,
  porque cada instituição tem a sua regra. Vai de 0 até o total de aulas (`400` fora disso; o banco também
  recusa, migração V17). Com ele, a resposta traz `faltasRestantes` e `situacaoFaltas` (`SEM_LIMITE`, `OK`,
  `ATENCAO` com 80% ou mais usados, `NO_LIMITE` e `EXCEDIDO`). Passar do limite não é bloqueado, só avisado.
  O `PUT` substitui tudo: sem esse campo no pedido, o limite é removido.
- **Tarefas "pendentes"** são todas as que ainda não foram concluídas (pendentes, em andamento e atrasadas),
  e a **conclusão das tarefas** (%) é calculada sobre todas elas.
- **"Atrasada" é calculada, não gravada**: uma tarefa não concluída com data de entrega anterior a hoje
  aparece como `ATRASADA`; se a data for adiada, o atraso some sozinho. Ler uma lista nunca escreve no banco.
  "Hoje" segue o `APP_TIMEZONE`, e não o fuso do servidor (a migração `V6` converteu as que estavam gravadas).
- **A tela de progresso** lê o banco poucas vezes (antes eram cerca de 28 consultas por visita).
- **Entrada inválida é erro 400, nunca 500.** JSON mal formado, corpo vazio, texto no lugar de número ou data
  em formato errado respondem `400` com o nome do campo (por exemplo, `O campo 'dataEntrega' está com valor,
  tipo ou formato inválido.`). Rotas que não existem e corpos grandes demais (`413`) também respondem em JSON.
- **Desligamento limpo e banco fora do ar:** ao receber Ctrl+C ou `docker stop`, o sistema termina os pedidos em
  andamento e fecha o banco. Se o banco estiver fora do ar na partida, ele escreve uma mensagem clara e encerra.
  Com o banco caindo depois de ligado, os pedidos respondem erro em até 10 s.
- **Imagem Docker:** roda sem privilégios de administrador e respeita o limite de memória do contêiner.
- **Segurança da web:**
  - Toda resposta leva cabeçalhos de segurança (CSP que só permite scripts do próprio sistema, `X-Frame-Options`,
    `nosniff`, `Cache-Control: no-store`, entre outros).
  - Pedidos que alteram dados vindos de **outro site** recebem `403` (proteção contra CSRF, conferindo `Origin` e
    `Sec-Fetch-Site`). Quem usa token `Bearer` ou programas como curl não é afetado. O cookie de sessão é
    `HttpOnly` e `SameSite=Lax`.
  - **Limite de tentativas de login:** 5 erros no mesmo e-mail a partir do mesmo IP, ou 20 erros de um IP, bloqueiam
    por 15 minutos (`429` com `Retry-After`; vale até para a senha certa durante o bloqueio e para e-mails que não
    existem). A contagem fica na memória: reiniciar o sistema a zera.
  - Recurso de **outra pessoa** responde `404` ("não encontrada"), igual a um id que não existe; vincular a
    disciplina de outra pessoa responde `400`, igual a uma disciplina inexistente.
  - Os logs não registram e-mail.
  - A sessão do navegador usa **só cookie** (`HttpOnly`, `SameSite=Lax`), nunca o id no endereço (`;jsessionid=`).
    Antes, quem abria o site pela primeira vez via a tela de login sem estilo e sem imagem, porque esse trecho no
    endereço do CSS fazia o servidor responder 404.
- **Front:** as telas oferecem exatamente os valores que o sistema aceita (prioridades `BAIXA`/`MEDIA`/`ALTA`,
  status `PENDENTE`/`EM_ANDAMENTO`/`CONCLUIDA`), e testes automáticos conferem isso, além de impedir arquivos
  estáticos acima de 300 KB e imagens sem uso. A ilustração do login e da página inicial é uma só, em WebP (96 KB;
  antes eram 8 imagens PNG, 28 MB no total).
- **Menu e topo num arquivo só:** o menu lateral e o topo (busca e atalho do perfil) ficam em
  `templates/fragmentos/app.html` e as telas os chamam, por exemplo `menu('tarefas')` destaca o item da tela.
  Para mudar o menu, edite esse arquivo uma vez. O painel (`dashboard.html`) ainda tem marcação própria.
- **Temas de cor:** toda a paleta vive em `static/css/tokens.css` e é **calculada** a partir de três números
  do tema: `--matiz` (o tom da cor), `--croma-marca` e `--croma-tom` (quão viva ela é). Há seis temas: `ameixa`,
  `azul`, `verde-azulado`, `terracota`, `verde-musgo` e `rosa`. Os números de cada um ficam no `:root`
  (`--tema-azul-matiz` etc.) e cada tema é um bloco curto que aponta para eles (`html[data-cor="azul"] { ... }`).
  Duas regras (classe `TemaDeCor`):
  - **Telas de fora** (página inicial, login, cadastro, recuperação de senha) são sempre `azul`, a cor da
    identidade do sistema, igual para todo mundo.
  - **Telas de dentro** (a área logada) usam a cor que a pessoa escolheu; quem não escolheu começa com `azul`.
  A pessoa escolhe a cor **no cadastro** e pode trocar depois em **Configurações**. A escolha fica **salva na
  conta** (coluna `usuarios.tema_cor`, migração `V7`; o banco só aceita os seis nomes e as contas antigas viram
  `azul`), então vale em qualquer computador. No login a cor é copiada para a sessão e é de lá que as telas a leem.
  Por isso, trocar a cor em outro computador só aparece aqui no próximo login. O tema chega à tela no atributo
  `data-cor` do `<html>`; qualquer valor que não seja um dos seis nomes vira `azul`. As cores de **significado**
  (verde de sucesso, vermelho de erro) não acompanham o tema. Para criar um tema novo: um valor a mais em
  `CorDoTema`, os três números e o bloco no `tokens.css`, a amostra em `escolha-de-cor.css` e uma migração que
  amplie o `CHECK` do banco (testes conferem que o enum, o CSS e o banco concordam).
- **Modo claro/escuro:** além da cor, a pessoa escolhe em **Configurações** entre `automatico` (segue o modo do
  computador ou do celular, é o padrão), `claro` e `escuro`. Fica salvo na conta (coluna `usuarios.tema_modo`,
  migração `V8`, com `CHECK` no banco) e vale em qualquer computador, assim como a cor. As **telas de fora**
  são sempre claras, iguais para todo mundo. No CSS, as cores que mudam entre os modos são escritas com
  `light-dark(<cor no claro>, <cor no escuro>)` e o `<html>` leva `data-modo="..."`, que escolhe o
  `color-scheme` (`html[data-modo="escuro"]` etc. em `tokens.css`). Os cartões usam `--superficie` (branca no
  claro, um tom escuro do tema no escuro), nunca branco escrito na mão. Por isso o modo funciona com qualquer das
  seis cores. Exige um navegador recente (`light-dark()` existe desde 2024).
  Estilos novos vão em classes do CSS, não no atributo `style` do HTML (exceção: as larguras das barras de
  progresso, que são dinâmicas); testes automáticos conferem isso e impedem tons escritos na mão.
- **Eventos que já passaram** podem ser editados (título, descrição, categoria); só mudar a data para o
  passado é recusado.

### Limitações conhecidas

Estes pontos foram encontrados ao testar a API e estão na lista de melhorias:

- **Excluir o perfil apenas desativa o usuário**.
- **O limite de tentativas de login guarda a contagem na memória**: reiniciar o sistema a zera, e vários
  servidores não a compartilhariam.
