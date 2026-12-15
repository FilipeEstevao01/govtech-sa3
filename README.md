# GovTech SA3
Protótipo acadêmico — Opção 4. Faculdade SENAI Fatesg, Desenvolvimento de Sistemas Distribuídos. Filipe Estevão Esposito de Oliveira (2741645). Professor Ramyres P. Aquino.

## Execução
Instale Docker Desktop com Compose v2. No PowerShell, na raiz do projeto:
```powershell
Copy-Item .env.example .env
# Edite .env e substitua as senhas e o segredo JWT por valores próprios.
docker compose up -d --build server
docker compose logs server
# Após aparecer GovTech TLS port 8443:
docker compose --profile demo run --rm client
docker compose exec db psql -U postgres -d govtech -f /verify.sql
docker compose down
```
Em Linux use `cp .env.example .env`. O primeiro build precisa de internet para baixar dependências e gerar certificados. Não publique .env. `down` preserva dados; `down -v` apaga dados e certificados (somente para reiniciar o laboratório). As senhas são inicializadas apenas na criação do volume do banco.

## Arquitetura
Cliente → TLS → interceptor (JWT, RBAC, auditoria) → serviço → PostgreSQL. Redes frontend e backend isoladas; o cliente não acessa diretamente o banco. O contêiner de certificados cria CA de demonstração e certificado com SAN server. Apenas o cliente recebe a CA; apenas o servidor recebe a chave privada.

## Contrato
Login emite JWT HS256 com expiração de 15 minutos, emissor e audiência. Consult consulta documento por id, órgão e titular. Issue emite registro simulado com UUID. Audit retorna até 100 eventos recentes. As chamadas são unary e síncronas no cliente.

## Política
- Cidadão: consulta documentos próprios.
- Servidor: consulta/emite somente no DETRAN.
- Administrador: consulta/emite em qualquer órgão.
- Auditor: consulta logs, sem emitir documentos.

A identidade e o órgão do operador são definidos no servidor; não são escolhidos pelo cliente. O interceptor rejeita acessos não autenticados e aplica a política antes da execução. O titular é conferido na consulta SQL.

## Auditoria
Eventos guardam sequência lógica, instante físico, ator, operação, endereço remoto observado e status gRPC. Tentativas de login inválidas registram somente identificador conhecido ou unknown. Não há senhas ou tokens no log. O banco serializa a cadeia SHA-256 por advisory lock; a conta da aplicação não pode alterar ou excluir eventos. O script verify.sql verifica sequência e encadeamento. Não é WORM absoluto: um administrador privilegiado pode adulterar toda a cadeia, e falhas anteriores à chegada do RPC (incluindo handshake TLS) não são registradas. A perda do banco impede o registro; o interceptor retorna UNAVAILABLE, mas uma emissão já persistida pode permanecer. Produção exigiria outbox transacional, identidade externa, gestão de segredos e ancoragem externa dos hashes.

## Validação
O cliente demonstra emissão, consulta própria, bloqueio entre órgãos, acesso sem token, token inválido, senha incorreta, tentativa de acessar outro titular e acesso à auditoria. Ele termina com erro se o resultado divergir. Execute e guarde a saída real. O script de verificação deve retornar invalid=0. Não foram medidos tempos de resposta neste material.

## Publicação no GitHub
Crie um repositório vazio, público ou com acesso para o professor. Inicialize Git, revise o código, faça commits reais por etapa e publique. Não invente histórico retroativo.
```bash
git init
git add pom.xml src
git commit -m "feat: implementar servico gRPC e seguranca SA3"
git add Dockerfile docker-compose.yml db scripts .gitignore .dockerignore .env.example
git commit -m "feat: configurar TLS e infraestrutura de auditoria"
git add README.md
git commit -m "docs: documentar execucao e validacao"
git branch -M main
git remote add origin URL_DO_REPOSITORIO
git push -u origin main
```
Faça alterações próprias e commits adicionais após testes. Este é um protótipo educacional, não um sistema oficial de emissão de documentos nem certificação de conformidade LGPD.
