# ✍️ EasyEssay

Plataforma colaborativa para escrita, análise e revisão de redações com correção por IA e revisão entre pares.

> **Nota:** Este projeto é uma demo de um outro repositório privado que eu tenho. Essa demo foi desenvolvida e testada inteiramente em ambiente local antes de ser enviada ao GitHub, por isso o histórico de commits é reduzido.

## ✨ Funcionalidades

- **📝 Editor de Redações** — Criação e edição de redações com contagem de palavras e suporte a rubricas personalizadas
- **🤖 Análise por IA** — Correção automática via Groq com notas por categoria (gramática, estilo, clareza, estrutura, conteúdo, pesquisa) e anotações inline no texto
- **👥 Revisão por Pares** — Sistema completo de peer review com comentários por categoria, seleção de texto e pontuação
- **🏘️ Comunidades** — Criação de comunidades públicas/privadas com tópicos, submissão de redações e painel do líder com acompanhamento de revisões
- **🔍 Explorar** — Feed com desafios de escrita e conteúdos da comunidade
- **💬 Mensagens** — Chat direto entre usuários com sistema de amizades e notificações em tempo real (WebSocket)
- **🌐 Internacionalização** — Suporte completo a Português (BR) e Inglês
- **🌙 Tema Escuro/Claro** — Alternância de tema

## 🛠️ Stack Tecnológica

| Camada | Tecnologia |
|---|---|
| **Frontend** | React · TypeScript · Vite · TailwindCSS · shadcn/ui · Wouter |
| **Backend** | Java 21 · Spring Boot 3 · Spring Data JPA (Hibernate) · Spring Security · WebSocket |
| **Banco de Dados** | PostgreSQL 15 |
| **IA** | Groq API (GPT-OSS 120B) via endpoint OpenAI-compatível |
| **Infraestrutura** | Docker · Docker Compose |

## 📁 Estrutura do Projeto

```
EasyEssayV2/
├── client/                    # Frontend React
│   └── src/
│       ├── components/        # Componentes reutilizáveis
│       ├── pages/             # Páginas da aplicação
│       ├── hooks/             # Custom hooks
│       └── lib/               # Utilitários
├── server/                    # Backend Spring Boot
│   ├── db/schema.sql          # Esquema do banco (criado automaticamente pelo Docker)
│   └── src/main/java/com/easyessay/
│       ├── controller/        # Controllers REST
│       ├── domain/            # Entidades, repositórios e serviços por domínio
│       ├── config/            # Segurança, CORS, rate limit, WebSocket
│       ├── security/          # Autenticação JWT
│       ├── notification/      # Notificações em tempo real
│       └── exception/         # Tratamento de erros
├── shared/                    # Schema compartilhado (Zod)
├── docker-compose.yml
├── vite.config.ts
└── .env.example
```

## 🚀 Como Executar

### Pré-requisitos

- [Docker](https://www.docker.com/) e Docker Compose
- [Node.js](https://nodejs.org/) 18+
- Uma chave de API do [Groq](https://console.groq.com/) (gratuita)

### 1. Clone o repositório

```bash
git clone https://github.com/AntoniHerbert/EasyEssayV2.git
cd EasyEssayV2
```

### 2. Configure as variáveis de ambiente

```bash
cp .env.example .env
```

Edite o `.env` e preencha:

```env
JWT_SECRET=uma_chave_secreta_longa_e_aleatoria
ENCRYPTION_KEY=0123456789abcdef0123456789abcdef
OPENAI_API_KEY=sua_chave_groq_aqui
OPENAI_BASE_URL=https://api.groq.com/openai/v1
AI_MODEL=openai/gpt-oss-120b
USE_REAL_AI=true
```

> Com `USE_REAL_AI=false` (ou sem chave), o backend usa uma análise simulada, útil para testar sem a API.

### 3. Faça o build do frontend

```bash
npm install
npx vite build
```

### 4. Suba os containers

```bash
docker compose up -d
```

Na primeira execução, o PostgreSQL cria as tabelas a partir de `server/db/schema.sql`.

### 5. Acesse a aplicação

Abra [http://localhost:8080](http://localhost:8080) no navegador.

## 🏗️ Arquitetura do Backend

O backend é organizado em **camadas por domínio** (`user`, `essay`, `community`, `explore`):

| Camada | Responsabilidade |
|---|---|
| **Controller** | Endpoints REST, leitura e validação das requisições |
| **Service** | Regras de negócio, transações e integração com a IA |
| **Repository** | Acesso ao banco com Spring Data JPA e consultas SQL |
| **Entity** | Mapeamento das tabelas (JPA / Hibernate) |
| **Config / Security** | Autenticação JWT por cookie, CORS, rate limit, WebSocket e arquivos estáticos |

## 📡 Principais Endpoints da API

| Método | Rota | Descrição |
|---|---|---|
| `POST` | `/api/auth/signup` | Cadastro de usuário |
| `POST` | `/api/auth/login` | Login |
| `POST` | `/api/essays` | Criar redação |
| `POST` | `/api/essays/:id/analyze` | Análise por IA |
| `POST` | `/api/essays/:id/peer-reviews` | Criar revisão |
| `POST` | `/api/peer-reviews/:id/corrections` | Adicionar correção |
| `POST` | `/api/communities` | Criar comunidade |
| `POST` | `/api/topics/:id/submissions` | Submeter redação a um tópico |
| `GET` | `/api/explore` | Feed de conteúdos |
