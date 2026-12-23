$kc = "http://localhost:8180"

# 1. Token admin master
$adminToken = (Invoke-RestMethod -Method Post -Uri "$kc/realms/master/protocol/openid-connect/token" `
  -ContentType "application/x-www-form-urlencoded" `
  -Body @{ grant_type="password"; client_id="admin-cli"; username="admin"; password="admin" }).access_token
$h = @{ Authorization="Bearer $adminToken"; "Content-Type"="application/json" }

# 2. Créer le realm YummyGoKeycloak
try {
  $null = Invoke-RestMethod -Method Post -Uri "$kc/admin/realms" -Headers $h -Body '{"realm":"YummyGoKeycloak","enabled":true}'
} catch {}

# 3. Créer le client apiGateway
try {
  $null = Invoke-RestMethod -Method Post -Uri "$kc/admin/realms/YummyGoKeycloak/clients" -Headers $h -Body (@{
    clientId="apiGateway"; name="YummyGo API Gateway"; enabled=$true; publicClient=$false
    secret="yummygo-gateway-secret"; standardFlowEnabled=$true; directAccessGrantsEnabled=$true
    serviceAccountsEnabled=$true; redirectUris=@("http://localhost:8090/*","http://localhost:8080/*"); webOrigins=@("+")
  } | ConvertTo-Json)
} catch {}

$clientUuid = (Invoke-RestMethod -Uri "$kc/admin/realms/YummyGoKeycloak/clients?clientId=apiGateway" -Headers $h)[0].id

# 4. Créer les rôles du client apiGateway
foreach ($role in @("admin","user","ADMIN","CUSTOMER","RESTAURANT","DRIVER")) {
  try {
    $null = Invoke-RestMethod -Method Post -Uri "$kc/admin/realms/YummyGoKeycloak/clients/$clientUuid/roles" -Headers $h -Body (@{ name=$role } | ConvertTo-Json)
  } catch {}
}

# 5. Créer les utilisateurs et leur attribuer les rôles
$users = @(
  @{ username="ahmed"; password="ahmed"; first="Ahmed"; last="Admin"; roles=@("admin","ADMIN") },
  @{ username="amine"; password="amine"; first="Amine"; last="Client"; roles=@("user","CUSTOMER") },
  @{ username="restaurateur"; password="restaurateur"; first="Dhouha"; last="Restaurant"; roles=@("RESTAURANT") },
  @{ username="livreur"; password="livreur"; first="Ayoub"; last="Livreur"; roles=@("DRIVER") }
)

foreach ($u in $users) {
  try {
    $null = Invoke-RestMethod -Method Post -Uri "$kc/admin/realms/YummyGoKeycloak/users" -Headers $h -Body (@{
      username=$u.username; enabled=$true; emailVerified=$true; firstName=$u.first; lastName=$u.last
      email="$($u.username)@yummygo.tn"
      credentials=@(@{ type="password"; value=$u.password; temporary=$false })
    } | ConvertTo-Json -Depth 4)
  } catch {}
  $uid = (Invoke-RestMethod -Uri "$kc/admin/realms/YummyGoKeycloak/users?username=$($u.username)" -Headers $h)[0].id
  $roleObjs = @()
  foreach ($r in $u.roles) {
    $roleObjs += Invoke-RestMethod -Uri "$kc/admin/realms/YummyGoKeycloak/clients/$clientUuid/roles/$r" -Headers $h
  }
  $null = Invoke-RestMethod -Method Post -Uri "$kc/admin/realms/YummyGoKeycloak/users/$uid/role-mappings/clients/$clientUuid" `
    -Headers $h -Body (ConvertTo-Json -InputObject @($roleObjs) -Depth 4)
}

Write-Host "Keycloak YummyGoKeycloak configure avec succes (clientId=apiGateway, secret=yummygo-gateway-secret)"
