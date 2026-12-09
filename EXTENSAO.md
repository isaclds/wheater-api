## Arquivos alterados/criados

[LogService.java](src/main/java/ifsc/edu/lll/service/LogService.java)
[OAuth2LoginSuccessHandler.java](src/main/java/ifsc/edu/lll/security/OAuth2LoginSuccessHandler.java)
[UserController.java](src/main/java/ifsc/edu/lll/controller/UserController.java)
[Log.java](src/main/java/ifsc/edu/lll/model/Log.java)
[LogRepository.java](src/main/java/ifsc/edu/lll/repository/LogRepository.java)


## Endpoints implementados 

Foi implementado o endpoint `/usuarios/${login}/historico` ele permite verificar passando o login do usuário se ele se logou ou não, caso o usuário passado não tenha efetuado login ele retorna 404.

## Alterações realizadas

Foi implementado para que no momento do login do usuário via OAuth seja registrado no banco o log do momento. Na busca ele verifica se a lista veio vazia, caso a lista venha vazia ele retorna 404

## Pendencias  

O 403 caso não seja admin ou o usuário registrado não foi implementado por conta de que não lembrava como lançar essa exceção em especifico.

A limitação de taxa não foi implementada porque não lembrava como pegava o usuário dentro de [RateLimitFilter.java](src/main/java/ifsc/edu/lll/security/RateLimitFilter.java) o que impactou no momento do desenvolvimento não conseguindo dar prosseguimento.