## Questão 1

### Arquivos Alterados

- application.properties
- Cliente.java
- ClienteRepository.java
- ClienteService.java
- OAuth2LoginSuccessHandler.java
- SecurityConfig.java
- UserController.java

### Alterações realizadas

Foi adicionado no model de cliente o booleano bloqueado, que indica a situação do cliente. Para acessa-lo foi criado o ClienteRepository e para consumir o ClienteRepository foi criado o Cliente service, onde é possível ativar o cliente, desativar o cliente e consultar o estado atual do cliente. 

Foi alterado o UserController para criar as rotas de PUT, DELETE e GET relacionado ao nome do usuário(login).

Para que só admins possam acessar a rota dentro de SecurityConfig foi adicionado que em todas as rotas começadas com `/usuarios/**` apenas admins terão acessos

### Endpoints

Para testar todos os endpoints é necessário alterar o `application.properties` e na variavel `app.admins` colocar seu nome de usuário do github, dessa forma você terá acesso de admin na aplicação. Após isso você deve realizar o login utilizando o github em `http://localhost:8080/oauth2/authorization/github`

1. Busca estado do usuário
```bash
curl --location 'http://localhost:8080/usuarios/isaclds' \
--header 'accept: */*' \
--header 'Authorization: Bearer eyJhbGciOiJIUzUxMiJ9.eyJpc3MiOiJ3ZWF0aGVyLWFwaSIsInN1YiI6ImlzYWNsZHMiLCJjaWQiOjEsInBhcGVsIjoiQURNSU4iLCJpYXQiOjE3OTY5NDg5NjMsImV4cCI6MTc5Njk1MDc2M30.PB49M-5KDuDDUiTRwHSoBpgXo7kKyI-ofBNTG2qrNDbCGwb0i_U98rB691P7-iDcDVfD_UQHmR2pbjbHA-2vMg'
```

- Resposta de sucesso se ativo:
```json
{
    "status": 200,
    "success": true,
    "title": "OK",
    "data": "Ativo"
}
```

- Resposta de sucesso se desativado:
```json
{
    "status": 200,
    "success": true,
    "title": "OK",
    "data": "Desativado"
}
```

2. Ativa usuário
```bash
curl --location --request PUT 'http://localhost:8080/usuarios/isaclds' \
--header 'accept: */*' \
--header 'Authorization: Bearer eyJhbGciOiJIUzUxMiJ9.eyJpc3MiOiJ3ZWF0aGVyLWFwaSIsInN1YiI6ImlzYWNsZHMiLCJjaWQiOjEsInBhcGVsIjoiQURNSU4iLCJpYXQiOjE3OTY5NDg5NjMsImV4cCI6MTc5Njk1MDc2M30.PB49M-5KDuDDUiTRwHSoBpgXo7kKyI-ofBNTG2qrNDbCGwb0i_U98rB691P7-iDcDVfD_UQHmR2pbjbHA-2vMg'
```

- Resposta de sucesso:
```json
{
    "status": 200,
    "success": true,
    "title": "OK",
    "data": "Ativado"
}
```

3. Bloqueia usuário
```bash
curl --location --request DELETE 'http://localhost:8080/usuarios/isaclds' \
--header 'accept: */*' \
--header 'Authorization: Bearer eyJhbGciOiJIUzUxMiJ9.eyJpc3MiOiJ3ZWF0aGVyLWFwaSIsInN1YiI6ImlzYWNsZHMiLCJjaWQiOjEsInBhcGVsIjoiQURNSU4iLCJpYXQiOjE3OTY5NDg5NjMsImV4cCI6MTc5Njk1MDc2M30.PB49M-5KDuDDUiTRwHSoBpgXo7kKyI-ofBNTG2qrNDbCGwb0i_U98rB691P7-iDcDVfD_UQHmR2pbjbHA-2vMg'
```
- Resposta de sucesso: 
```json
{
    "status": 200,
    "success": true,
    "title": "OK",
    "data": "Desativado"
}
```

Em todos os endpoints podem ocorrer falhas de `403` caso você não tenha se colocado como admin ou `401` caso você não tenha logado ou inserido seu token Bearer

```json
{
    "status": 401,
    "success": false,
    "title": "Não autenticado",
    "data": null
}
```

```json
{
    "status": 403,
    "success": false,
    "title": "Acesso negado",
    "data": null
}
```

## Questão 2




