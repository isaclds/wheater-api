# Relatório — Weather API, Unidade 3 (branch `melhorias1`)

Este relatório descreve como instalar, implantar e executar o backend e como cada uma das
quatro extensões da Unidade 3 foi implementada: autenticação e autorização com OAuth2,
histórico de acessos para auditoria, controle de recursos e melhora da responsividade.

## 1. Instalação

**Pré-requisitos**

- Java 25 (JDK)
- Git
- Uma conta no GitHub, para criar o OAuth App usado no login

**Passos**

1. Clonar o repositório e entrar no branch das melhorias:
   ```bash
   git clone https://github.com/isaclds/wheater-api.git
   cd wheater-api
   git checkout melhorias1
   ```
2. Criar um OAuth App no GitHub (*Settings → Developer settings → OAuth Apps → New OAuth App*):
   - *Homepage URL*: `http://localhost:8080`
   - *Authorization callback URL*: `http://localhost:8080/login/oauth2/code/github`
   - Anotar o *Client ID* e gerar um *Client Secret*.
3. Definir as variáveis de ambiente (ver seção 2.4).
4. Compilar e testar:
   ```bash
   ./gradlew build
   ```

O Gradle Wrapper baixa o Gradle e as dependências automaticamente. Não é preciso instalar banco de dados:
o H2 roda embutido na aplicação.

## 2. Implantação e execução

### 2.1 Execução local

```bash
./gradlew bootRun
```

A API sobe em `http://localhost:8080`. A documentação interativa (Swagger) fica em `/docs`.

### 2.2 Execução a partir do jar

```bash
./gradlew bootJar
java -jar build/libs/weather-api-0.0.1-SNAPSHOT.jar
```

### 2.3 Execução com Docker

O repositório inclui um `Dockerfile` com dois estágios (compilação com JDK 25, imagem final com JRE 25):

```bash
docker build -t weather-api .
docker run -p 8080:8080 \
  -e GITHUB_CLIENT_ID=... -e GITHUB_CLIENT_SECRET=... \
  -e JWT_SECRET=... -e APP_ADMINS=seu-login-github \
  weather-api
```

### 2.4 Variáveis de ambiente e configurações

| Variável | Propriedade | Descrição | Padrão |
|---|---|---|---|
| `GITHUB_CLIENT_ID` | `spring.security.oauth2.client.registration.github.client-id` | Client ID do OAuth App | `nao-configurado` (a aplicação sobe, mas o login falha) |
| `GITHUB_CLIENT_SECRET` | `...github.client-secret` | Client Secret do OAuth App | `nao-configurado` |
| `JWT_SECRET` | `jwt.secret` | Segredo de assinatura do JWT (mínimo 32 bytes). **Definir em produção.** | valor de desenvolvimento |
| `APP_ADMINS` | `app.admins` | Logins do GitHub com papel ADMIN, separados por vírgula | vazio |
| — | `rate-limit.*` | Controle de taxa (seção 3.3) | ver seção 3.3 |
| — | `previsao.concorrencia`, `previsao.fila` | Pool de consultas paralelas (seção 3.4) | 8 e 500 |

Qualquer propriedade pode ser sobrescrita por variável de ambiente no formato do Spring
(ex.: `SPRING_DATASOURCE_URL`).

### 2.5 Pontos para um deploy real

- **URL de callback:** o OAuth App precisa ter cadastrada a URL de produção, no formato
  `https://SEU_HOST/login/oauth2/code/github`.
- **HTTPS e proxy reverso:** atrás de um proxy que termina o TLS, definir
  `server.forward-headers-strategy=native` para que o redirecionamento do OAuth2 use `https` e para
  que o controle de taxa enxergue o IP real do cliente.
- **Banco de dados:** por padrão o H2 é em memória com `ddl-auto=create-drop`, e os dados (usuários e logs)
  são perdidos a cada reinício. Para persistir, usar um H2 em arquivo
  (`SPRING_DATASOURCE_URL=jdbc:h2:file:./data/weather`, `SPRING_JPA_HIBERNATE_DDL_AUTO=update`) ou apontar
  para outro banco relacional.
- **Segredos:** `JWT_SECRET` e `GITHUB_CLIENT_SECRET` devem vir do ambiente, nunca do repositório.

## 3. Implementação das extensões

### 3.1 Autenticação e autorização (OAuth2 com GitHub)

**Escolha:** a identificação e a verificação de credenciais são feitas pelo GitHub (OAuth2, fluxo
*authorization code*). A sessão é mantida **no cliente, com JWT**: depois do login o cliente
guarda o token e o envia em `Authorization: Bearer ...`. O login por e-mail e senha foi removido.

**Fluxo**

1. O usuário abre `GET /oauth2/authorization/github` no navegador e é redirecionado ao GitHub.
2. Após autorizar, o GitHub chama `/login/oauth2/code/github`. O Spring Security conclui o fluxo.
3. `OAuth2LoginSuccessHandler` cadastra o cliente no primeiro acesso (ou atualiza o perfil nos seguintes)
   e responde com um JWT próprio da API:
   ```json
   {"status":200,"success":true,"title":"OK",
    "data":{"accessToken":"<jwt>","tokenType":"Bearer","expiresIn":1800}}
   ```
4. As chamadas seguintes usam o token. `JwtAuthenticationFilter` o valida e monta a autenticação com o papel.

A sessão HTTP existe só durante o fluxo OAuth2 (guarda o parâmetro `state`) e é invalidada ao final.

**Cadastro de usuário:** tabela `clientes` (entidade `Cliente`): `id`, `github_id` (único), `login`, `nome`,
`email` (pode ser nulo, pois o GitHub só informa e-mails públicos), `papel` e `criado_em`.
Nenhuma senha é armazenada.

**Papéis:** `USER` (padrão) e `ADMIN`. Quem tem o login listado em `APP_ADMINS` recebe `ADMIN` a cada login.
O papel vai no JWT (claim `papel`) e vira a autoridade `ROLE_<papel>` no Spring Security.
Grupos de usuários não foram implementados.

**Regras de acesso**

| Rota | Acesso |
|---|---|
| `GET /previsao/**`, `GET /ping`, `/docs/**` | Público |
| `/oauth2/**`, `/login/oauth2/**` | Público (fluxo de login) |
| `/admin/**` | Somente `ADMIN` (403 para `USER`, 401 sem token) |
| Demais rotas (`/alertas/**`, `/auth/me`) | Autenticado |

**Endpoint adicional:** `GET /auth/me` devolve `{id, login, nome, email, papel}` do dono do token.

**Software adicional:** conta e OAuth App no GitHub; biblioteca `spring-boot-starter-oauth2-client`.

### 3.2 Histórico de acessos (auditoria)

`LogAcessoFilter` registra no banco, para cada requisição, o usuário (id e login do GitHub, ou anônimo),
método, endpoint (somente o caminho, sem a query string, que pode conter segredos), status da resposta e
instante. Os registros ficam na tabela `logs_acesso` (entidade `LogAcesso`). Documentação e arquivos
estáticos do Swagger não são registrados. Falha ao gravar o log não derruba a resposta ao cliente.

O filtro fica antes do controle de taxa, então as respostas 429 também são registradas. Nesse caso o
acesso aparece como anônimo, pois a resposta é gerada antes da autenticação.

**Consulta (somente ADMIN):** `GET /admin/logs`, com filtros opcionais combináveis:

| Parâmetro | Tipo | Descrição |
|---|---|---|
| `clienteId` | número | Acessos de um usuário |
| `endpoint` | texto | Caminho exato (ex.: `/previsao/BR`) |
| `status` | número | Status HTTP (ex.: `429`) |
| `inicio`, `fim` | ISO-8601 com fuso | Intervalo, inclusivo (ex.: `2026-12-01T00:00:00Z`) |
| `limite` | número | Máximo de registros (padrão 100, máximo 1000) |

Os mais recentes vêm primeiro. Resposta: `200` com envelope `ApiResponse` e a lista em `data`
(`id`, `clienteId`, `usuario`, `metodo`, `endpoint`, `status`, `dataHora`); `400` se `inicio` for posterior a `fim`.

### 3.3 Controle de recursos (Bucket4j)

**Técnica:** balde de fichas com reabastecimento contínuo (`refillGreedy`), que na prática se
comporta como balde furado. A implementação é a da biblioteca **Bucket4j**
(`com.bucket4j:bucket4j_jdk17-core:8.20.0`); a versão anterior, uma janela fixa escrita à mão, foi substituída.

**Funcionamento:** cada requisição consome uma ficha do balde da sua origem. O balde tem capacidade igual ao
limite e recebe as fichas de volta de forma contínua ao longo da janela. Sem fichas, a API responde
`429 Too Many Requests`, com os cabeçalhos `Retry-After`, `X-RateLimit-Limit` e `X-RateLimit-Remaining`.

**Escopo:** um balde **por IP de origem e por perfil**. Há dois perfis:

| Perfil | Aplica-se a | Propriedades | Padrão |
|---|---|---|---|
| padrão | todos os endpoints, exceto os isentos | `rate-limit.limit`, `rate-limit.window-seconds` | 30 req / 60 s |
| previsão | `/previsao/**` (aciona APIs externas) | `rate-limit.previsao.limit`, `rate-limit.previsao.window-seconds` | 20 req / 60 s |

`rate-limit.enabled=false` desliga o controle. `/ping`, `/docs` e o Swagger não são limitados.

**IP de origem:** usa o endereço da conexão. O cabeçalho `X-Forwarded-For` não é lido diretamente, pois
qualquer cliente poderia forjá-lo para escapar do limite. Atrás de proxy confiável, usar
`server.forward-headers-strategy=native`.

**Software adicional:** biblioteca Bucket4j.

### 3.4 Melhora da responsividade (concorrência)

**Gargalo identificado:** `PrevisaoService.buscaPrevisaoPorPais` e `buscaPrevisaoPorEstado` percorriam as cidades
em sequência, e cada cidade faz chamadas HTTP bloqueantes (geocoding e, depois, Open-Meteo ou NASA POWER).
O tempo de resposta crescia com o número de cidades.

**Abordagem:** assíncrona, com `CompletableFuture` sobre um pool de threads. Todas as cidades são disparadas
de uma vez e o serviço espera o conjunto, de modo que o tempo total tende ao da cidade mais lenta, em vez da soma.
A ordem do resultado é a das cidades, e uma falha propaga a exceção original, mantendo as respostas de erro de antes.

**Pool:** o bean `previsaoExecutor` é um `ThreadPoolTaskExecutor` de tamanho fixo, para não disparar rajadas
descontroladas contra as APIs externas. Se a fila enche, a própria thread da requisição executa a tarefa
(`CallerRunsPolicy`).

| Propriedade | Descrição | Padrão |
|---|---|---|
| `previsao.concorrencia` | Número de threads do pool | 8 |
| `previsao.fila` | Capacidade da fila de tarefas | 500 |

`PrevisaoServiceConcorrenciaTest` simula 5 cidades de 200 ms cada: em paralelo o total fica abaixo de 700 ms
(sequencial seriam cerca de 1000 ms), e a ordem é preservada.

## 4. Testes

```bash
./gradlew test
```

Foram adicionados testes de integração para o histórico de acessos e a restrição por papel
(`LogAcessoTest`), para o controle de taxa com perfis e cabeçalho forjado (`RateLimitFilterTest`) e para a
concorrência (`PrevisaoServiceConcorrenciaTest`). Os testes que dependiam do login por senha foram removidos,
já que essa funcionalidade deixou de existir.

## 5. Software adicional utilizado

- GitHub (OAuth App) como provedor de identidade
- Spring Security OAuth2 Client
- Bucket4j 8.20.0
- Docker (opcional, para implantação)