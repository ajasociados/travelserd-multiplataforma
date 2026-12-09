#!/usr/bin/env python3
# Datos de República Dominicana para la app de escritorio (Shared/destino-rd.json).
# Las mismas ciudades y aeropuertos que Data.kt / Data.swift de TravelsERD.
import json, os
root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
cities = [("Santo Domingo","Distrito Nacional",18.4861,-69.9312),("Punta Cana","La Altagracia",18.5818,-68.4043),("Bávaro","La Altagracia",18.68,-68.45),
  ("Santiago de los Caballeros","Santiago",19.4517,-70.697),("Puerto Plata","Puerto Plata",19.7934,-70.6884),("La Romana","La Romana",18.4273,-68.9728),
  ("Bayahíbe","La Altagracia",18.37,-68.84),("Samaná","Samaná",19.205,-69.336),("Las Terrenas","Samaná",19.311,-69.542),("Las Galeras","Samaná",19.287,-69.2),
  ("Sosúa","Puerto Plata",19.752,-70.517),("Cabarete","Puerto Plata",19.75,-70.408),("Boca Chica","Santo Domingo",18.45,-69.606),
  ("Juan Dolio","San Pedro de Macorís",18.425,-69.43),("San Pedro de Macorís","San Pedro de Macorís",18.461,-69.308),("Higüey","La Altagracia",18.615,-68.708),
  ("Miches","El Seibo",18.983,-69.048),("Jarabacoa","La Vega",19.116,-70.637),("Constanza","La Vega",18.909,-70.745),("La Vega","La Vega",19.222,-70.529),
  ("Barahona","Barahona",18.2085,-71.1008),("Pedernales","Pedernales",18.038,-71.744),("Monte Cristi","Monte Cristi",19.848,-71.645)]
airports = [("SDQ","Aeropuerto Internacional de Las Américas","Santo Domingo"),("PUJ","Aeropuerto Internacional de Punta Cana","Punta Cana"),
  ("STI","Aeropuerto Internacional del Cibao","Santiago"),("POP","Aeropuerto Internacional Gregorio Luperón","Puerto Plata"),
  ("LRM","Aeropuerto Internacional de La Romana","La Romana"),("AZS","Aeropuerto Internacional Presidente Juan Bosch (El Catey)","Samaná"),
  ("JBQ","Aeropuerto Internacional La Isabela","Santo Domingo")]
rd = {"code":"DO","es":"República Dominicana","en":"Dominican Republic","currency":"DOP","tz":"America/Santo_Domingo",
  "cities":[{"name":n,"region":r,"lat":a,"lon":o} for n,r,a,o in cities],
  "airports":[{"code":c,"name":n,"city":ci} for c,n,ci in airports],
  "emergency":[{"es":"Emergencias (policía, ambulancia, bomberos)","en":"Emergencies (police, ambulance, fire)","number":"911"}],
  "entry":{"name":"E-Ticket","url":"https://eticket.migracion.gob.do/","keepsQR":True,
    "es":"Es el formulario electrónico obligatorio de Migración, Aduanas y Salud Pública para entrar y salir de República Dominicana por avión. Es GRATIS: no pagues en sitios que lo cobran.",
    "en":"It is the mandatory electronic form of Immigration, Customs and Public Health to enter and leave the Dominican Republic by air. It is FREE: don't pay on websites that charge for it."}}
json.dump([rd], open(f"{root}/Shared/destino-rd.json","w"), ensure_ascii=False, indent=1)
print("Shared/destino-rd.json:", len(cities), "ciudades,", len(airports), "aeropuertos")
