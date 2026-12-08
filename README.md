# Trecholog Core

Backend para importar rotas de entrega, preservar os registros da transportadora, consolidar encomendas do mesmo destino físico e otimizar a sequência de visitas pelo tempo estimado nas vias.

A aplicação utiliza Java 21, Spring Boot 4.2.0, Spring MVC, Spring Data JPA, Spring Security, PostgreSQL e Flyway. As versões de referência estão no pom.xml e no Maven Wrapper. Não é necessário instalar Maven separadamente.

## Preparação e execução

Requisitos: JDK 21 e PostgreSQL disponível. Os testes foram validados com PostgreSQL 18.

Crie um banco e uma conta com permissão para executar as migrations Flyway. Configure as variáveis no terminal que iniciará a aplicação. Exemplo em PowerShell, substituindo as credenciais pelas do seu banco:

~~~powershell
$env:SPRING_DATASOURCE_URL = 'jdbc:postgresql://localhost:5432/trecholog'
$env:SPRING_DATASOURCE_USERNAME = 'trecholog'
$env:SPRING_DATASOURCE_PASSWORD = 'defina_a_senha_do_banco'
.\mvnw.cmd spring-boot:run
~~~

No IntelliJ, informe as mesmas variáveis em Run → Edit Configurations → Environment variables. Um arquivo .env não é carregado automaticamente pelo Spring Boot.

A porta padrão é 8080; SERVER_PORT permite alterá-la. O endpoint de saúde é http://localhost:8080/api/health.

O Flyway cria e atualiza a estrutura. O Hibernate valida o schema; não cria nem altera tabelas automaticamente. Migrations já aplicadas devem ser preservadas.

Para gerar e executar o JAR:

~~~powershell
.\mvnw.cmd clean verify
java -jar target/trecholog-core-0.0.1-SNAPSHOT.jar
~~~

O comando verify também executa os testes e requer o banco de testes descrito abaixo.

## Execução com Docker

Com o Docker Desktop iniciado e usando containers Linux, execute na raiz do projeto:

~~~shell
docker compose up --build -d --wait
~~~

O Dockerfile compila com Java 21 e o Maven Wrapper do projeto. A imagem final executa como usuário sem privilégios. O Compose inicia PostgreSQL 18, aguarda o banco ficar disponível, inicia o backend e depois o frontend; o Flyway aplica as migrations automaticamente. Não é necessário instalar Java, Maven, Node.js ou PostgreSQL no computador para essa opção.

O repositório do frontend deve estar disponível em `trecholog-frontend/`, com seu Dockerfile e configuração Nginx. Essa pasta é um repositório separado e permanece ignorada pelo Git do backend. O frontend é compilado com Node.js e servido pelo Nginx em http://localhost:3000. As chamadas `/api` são encaminhadas ao backend pela rede interna, mantendo sessão e CSRF na mesma origem. Use `FRONTEND_PORT` para alterar a porta da interface.

A API fica em http://localhost:8080 e o Swagger em http://localhost:8080/swagger-ui/index.html. O banco fica acessível apenas na rede interna do Compose e possui um volume persistente. Essa execução cria um banco separado do PostgreSQL instalado no computador. Pare a aplicação no IntelliJ antes de usar a mesma porta, ou altere APP_PORT.

Os valores padrão são destinados ao desenvolvimento local. Para personalizar porta, credenciais ou integrações, copie `.env.example` para `.env`, edite os valores e execute o comando acima novamente. O Compose lê esse arquivo; ele permanece ignorado pelo Git. Alterar as credenciais no arquivo não altera usuários de um banco já inicializado. OSRM e Nominatim permanecem desabilitados até serem configurados; não são instalados pelo Compose.

~~~shell
docker compose logs -f app
docker compose down
~~~

O comando down para os serviços e preserva os dados. Não acrescente `--volumes` se quiser manter as rotas e contas cadastradas. Após mudar código, execute novamente up com --build. A compilação da imagem não executa a suíte de testes, que continua sendo executada separadamente com Maven verify e um banco de testes.

## Documentação e uso da API

A documentação interativa está em [Swagger UI](http://localhost:8080/swagger-ui/index.html). Ela é gerada pelo Springdoc a partir do código e inclui contratos, validações, autenticação e respostas de erro. SWAGGER_ENABLED=false desabilita o Swagger UI e o endpoint OpenAPI.

A autenticação utiliza sessão HTTP. A conta autenticada determina o proprietário dos dados; usuarioId não deve ser enviado nos corpos, formulários ou parâmetros das requisições.

Para testar pelo Swagger UI:

1. Execute a operação de obtenção do token CSRF.
2. Cadastre uma conta. A senha precisa ter de 12 a 72 caracteres, respeitando também o limite de 72 bytes em UTF-8.
3. Execute o login com email e senha.
4. Obtenha um novo token CSRF após o login. O Swagger envia o valor do cookie XSRF-TOKEN no cabeçalho X-XSRF-TOKEN.
5. Importe o arquivo, consulte as encomendas, agrupe os destinos e execute a geocodificação quando necessária.
6. Envie sua origem GPS para otimizar a rota e consulte a sequência e o trajeto.
7. Inicie a execução e resolva as paradas como concluídas ou não realizadas. A não realização exige motivo.
8. Consulte o progresso. Ao resolver todas as paradas, a rota é concluída.
9. Ao terminar, execute o logout.

O navegador administra o cookie de sessão após o login; não é necessário copiar JSESSIONID para o botão Authorize.

Para outros clientes HTTP, preserve os cookies recebidos e envie o token retornado pela operação CSRF no cabeçalho indicado por headerName. Login e logout removem o token anterior do navegador: obtenha outro token antes do próximo comando. Basic Auth e tokens JWT não são utilizados.

As rotas podem ser listadas com paginação: pagina inicia em zero e tamanho aceita de 1 a 100. O detalhe da rota inclui as encomendas originais; os destinos agrupados possuem uma consulta própria. Os contratos completos estão no Swagger.

Uma rota pendente pode ser otimizada novamente com outra origem GPS, preservando os dados originais das encomendas. O frontend permite corrigir a origem pelo mapa ou por coordenadas antes de recalcular. O novo ponto só é persistido se a otimização for concluída com sucesso.

`DELETE /api/rotas/{id}` exclui definitivamente uma rota da conta autenticada junto com encomendas e destinos, em uma transação. Exige sessão e CSRF; retorna 204 no sucesso, 404 para rota ausente ou de outra conta e 409 para rota em andamento. O frontend exige confirmação antes de enviar a exclusão.

## Arquivos e regras de processamento

São aceitos CSV em UTF-8 e XLSX com as colunas:

AT ID, Sequence, Stop, SPX TN, Destination Address, Bairro, City, Zipcode/Postal code, Latitude e Longitude.

O limite é 10 MB por arquivo e 10.000 registros. Cada linha representa uma encomenda. Sequence e Stop podem estar ausentes ou conter "-"; seus valores originais são preservados.

Importação, agrupamento, geocodificação, otimização e início da execução são operações explícitas. Importar não inicia automaticamente as etapas seguintes.

O agrupamento distingue números e complementos relevantes. Stop e Sequence não identificam o imóvel. Encomendas ambíguas permanecem registradas e sinalizadas para revisão.

A geocodificação prioriza coordenadas originais válidas. Destinos sem coordenadas válidas impedem a otimização; não são descartados nem omitidos silenciosamente.

A otimização prioriza concluir as entregas da mesma rua em sequência. Identifica a rua pelo logradouro normalizado, cidade e estado; sem cidade, utiliza o bairro como referência. Destinos sem identificação suficiente permanecem independentes. Cada imóvel continua sendo uma parada individual, com seus complementos e encomendas preservados.

O OSRM Table fornece custos direcionais de tempo e distância. O Nearest Neighbor conclui a rua atual antes de selecionar outra. A melhoria com 2-opt e realocação de blocos reduz o tempo sem separar as visitas da mesma rua. A numeração auxilia nos desempates, sem impor ordem crescente ou decrescente. A sequência original permanece como referência de comparação; só uma versão com continuidade das ruas pode ser escolhida como alternativa.

Parte da origem GPS e termina na última parada, sem retorno obrigatório à origem. Essa preferência pode aumentar o tempo estimado em relação a uma sequência com retornos. Não garante ótimo matemático nem considera trânsito em tempo real. A continuidade é das visitas aos destinos: sentidos de circulação e acessos ainda podem exigir atravessar uma via novamente. Rotas já otimizadas só recebem a nova sequência quando o usuário solicita nova otimização de uma rota pendente.

O OSRM Route fornece o trajeto em GeoJSON MultiLineString. Consultas grandes são divididas em blocos, sem inventar ligações em linha reta entre eles. As estimativas desse trajeto são apresentadas separadamente das estimativas da otimização.

Se o roteamento externo falhar, a consulta mantém a sequência disponível e informa erroTrajeto. Uma geometria válida é persistida para reutilização e invalidada quando a rota é reotimizada ou suas coordenadas mudam.

A execução não depende de nova consulta ao OSRM. Repetir a mesma resolução não duplica contagens; paradas já resolvidas não podem ser alteradas. Cada parada inclui um link para navegação externa.

## Integrações

As integrações ficam desabilitadas por padrão. Para habilitar uma delas, configure sua URL base e a variável ENABLED correspondente. A URL aponta para o servidor; os clientes acrescentam os caminhos search, table/v1 e route/v1.

Não é necessário registrar um domínio para consultar um servidor remoto. Para uma instância executada no seu computador, informe sua URL local e porta reais.

| Variável | Padrão |
|---|---|
| NOMINATIM_ENABLED | false |
| NOMINATIM_BASE_URL | vazio |
| NOMINATIM_USER_AGENT | Trecholog/0.0.1 |
| NOMINATIM_CONNECT_TIMEOUT | 3s |
| NOMINATIM_READ_TIMEOUT | 5s |
| NOMINATIM_REQUEST_INTERVAL | 1s |
| NOMINATIM_NEGATIVE_CACHE_TTL | 1h |
| NOMINATIM_FAILURE_CACHE_TTL | 1m |
| OSRM_ENABLED | false |
| OSRM_BASE_URL | vazio |
| OSRM_USER_AGENT | Trecholog/0.0.1 |
| OSRM_PROFILE | driving |
| OSRM_CONNECT_TIMEOUT | 3s |
| OSRM_READ_TIMEOUT | 10s |
| OSRM_REQUEST_INTERVAL | 1s |
| OSRM_MAX_COORDINATES | 100 |
| OPTIMIZATION_MAX_DESTINATIONS | 300 |
| OPTIMIZATION_MAX_ITERATIONS | 100 |

O Nominatim deve oferecer a busca compatível com jsonv2 e detalhes de endereço. O OSRM deve oferecer Table com duração e distância e Route com geometria GeoJSON. Os clientes atuais não implementam autenticação por chave de API; um provedor que a exija precisará de adaptação.

O intervalo do OSRM é compartilhado entre Table e Route na mesma instância da aplicação. Chamadas externas ocorrem fora de transações do banco.

Para testes pontuais com endereços públicos, o servidor Nominatim é https://nominatim.openstreetmap.org. Sua [política de uso](https://operations.osmfoundation.org/policies/nominatim/) limita a aplicação inteira a uma requisição por segundo, restringe lotes e tarefas recorrentes e orienta não enviar dados pessoais ou confidenciais. Não utilize planilhas reais de entrega nesse servidor. Para o uso regular do produto, escolha instância própria ou provedor adequado.

Servidores públicos de roteamento também possuem limites e disponibilidade restrita; consulte a [política do servidor de demonstração OSRM](https://routing.openstreetmap.de/about.html). A aplicação não os trata como infraestrutura ilimitada.

## Segurança e operação

As senhas são armazenadas com BCrypt, custo 12. A sessão utiliza cookie HttpOnly, SameSite=Lax e proteção contra fixação de sessão. A sessão expira após 30 minutos de inatividade, configuráveis por SESSION_TIMEOUT.

SESSION_COOKIE_SECURE=false permite o desenvolvimento por HTTP local. Em produção, utilize HTTPS e SESSION_COOKIE_SECURE=true. O cookie CSRF permanece legível pelo JavaScript para envio do cabeçalho; ele não substitui a sessão de autenticação.

As sessões ficam na memória da instância e são encerradas ao reiniciar o backend. Os dados das rotas permanecem no PostgreSQL. A configuração atual atende a uma instância da aplicação; múltiplas réplicas exigem planejamento de sessões e limites externos compartilhados.

Na publicação, configure limites de requisições e terminação TLS no proxy e mantenha banco e credenciais fora de acesso público. Não versione credenciais nem os arquivos de configuração local ignorados pelo Git.

As respostas de erro incluem status, mensagem, caminho, campos ou problemas de importação e requisicaoId. O mesmo identificador aparece no cabeçalho X-Request-Id e nos logs. Os logs HTTP registram método, caminho, status e duração; não registram corpos, cookies, senhas nem cabeçalhos de autenticação.

## Testes

Os testes usam um PostgreSQL exclusivo e servidores HTTP simulados locais para Nominatim e OSRM. Não dependem dos provedores públicos.

Configuração padrão do banco de testes: localhost:55432, banco trecholog_teste, usuário trecholog_teste e senha trecholog_teste. É possível substituí-la por TEST_DATABASE_URL, TEST_DATABASE_USERNAME e TEST_DATABASE_PASSWORD.

Com Docker disponível:

~~~powershell
docker run --detach --rm --name trecholog-postgres-teste -e POSTGRES_DB=trecholog_teste -e POSTGRES_USER=trecholog_teste -e POSTGRES_PASSWORD=trecholog_teste -p 127.0.0.1:55432:5432 postgres:18-alpine
.\mvnw.cmd clean verify
docker stop trecholog-postgres-teste
~~~

Use um banco exclusivo: os testes criam e removem seus próprios registros.

A suíte cobre persistência, CSV/XLSX, preservação dos dados originais, agrupamento, geocodificação, matrizes e algoritmos direcionais, falhas HTTP, cache, concorrência, rollback, execução, cadastro, login, logout, CSRF, isolamento entre contas e documentação OpenAPI. O fluxo completo é exercitado com integrações simuladas.

A compatibilidade e os limites de uma instância externa real devem ser validados antes da publicação. Alterar o provedor não transforma resultados simulados em validação desse provedor.
