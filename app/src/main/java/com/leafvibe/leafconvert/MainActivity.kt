package com.leafvibe.leafconvert
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.util.Locale
class MainActivity: ComponentActivity(){ override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{ ConvertScreen() }}}
@Composable fun ConvertScreen(){
 val groups=listOf("Longueur","Masse","Volume","Température","Vitesse","Données")
 val units=mapOf("Longueur" to listOf("m","km","cm","mm","mile","pied"),"Masse" to listOf("kg","g","mg","tonne","livre"),"Volume" to listOf("L","mL","m³","gallon US"),"Température" to listOf("°C","°F","K"),"Vitesse" to listOf("m/s","km/h","mph"),"Données" to listOf("octet","Ko","Mo","Go","To"))
 var group by remember{mutableStateOf(groups[0])}; var from by remember{mutableStateOf("m")}; var to by remember{mutableStateOf("km")}; var value by remember{mutableStateOf("1000")}; var result by remember{mutableStateOf("")}
 val prefs= androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("leafconvert",0)
 var history by remember{mutableStateOf(prefs.getStringSet("history",emptySet())?.toList()?:emptyList())}
 fun factor(u:String):Double=when(u){"km"->1000.0;"cm"->0.01;"mm"->0.001;"mile"->1609.344;"pied"->0.3048;"g"->0.001;"mg"->0.000001;"tonne"->1000.0;"livre"->0.45359237;"mL"->0.001;"m³"->1000.0;"gallon US"->3.785411784;"km/h"->1/3.6;"mph"->0.44704;"Ko"->1024.0;"Mo"->1048576.0;"Go"->1073741824.0;"To"->1099511627776.0;else->1.0}
 fun convert():String { val x=value.replace(',','.').toDoubleOrNull()?:return "Valeur invalide"; val y=if(group=="Température"){ val c=when(from){"°F"->(x-32)*5/9;"K"->x-273.15;else->x}; when(to){"°F"->c*9/5+32;"K"->c+273.15;else->c} } else x*factor(from)/factor(to); return String.format(Locale.FRANCE,"%.8g %s = %.8g %s",x,from,y,to) }
 MaterialTheme(colorScheme=lightColorScheme(primary=Color(0xFF28734A),secondary=Color(0xFF9A704B))){
 Scaffold(topBar={CenterAlignedTopAppBar(title={Text("LeafConvert")})}){p->Column(Modifier.fillMaxSize().padding(p).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
 Text("Convertisseur universel",style=MaterialTheme.typography.headlineSmall)
 Text("Catégorie"); Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){groups.forEach{FilterChip(selected=group==it,onClick={group=it;from=units[it]!!.first();to=units[it]!!.getOrElse(1){units[it]!!.first()};result=""},label={Text(it)})}}
 Text("Unité de départ"); Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){units[group]!!.forEach{FilterChip(selected=from==it,onClick={from=it;result=""},label={Text(it)})}}
 Text("Unité d’arrivée"); Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){units[group]!!.forEach{FilterChip(selected=to==it,onClick={to=it;result=""},label={Text(it)})}}
 OutlinedTextField(value=value,onValueChange={value=it;result=""},label={Text("Valeur à convertir")},modifier=Modifier.fillMaxWidth())
 Button(onClick={result=convert();if(!result.startsWith("Valeur")){history=(listOf(result)+history).distinct().take(50);prefs.edit().putStringSet("history",history.toSet()).apply()}},modifier=Modifier.fillMaxWidth()){Text("Convertir")}
 if(result.isNotEmpty()) ElevatedCard{Text(result,Modifier.padding(16.dp),style=MaterialTheme.typography.titleMedium)}
 Text("Historique récent",style=MaterialTheme.typography.titleMedium)
 LazyColumn(verticalArrangement=Arrangement.spacedBy(6.dp)){items(history){Text(it,Modifier.fillMaxWidth().padding(8.dp))}}
 TextButton(onClick={history=emptyList();prefs.edit().remove("history").apply()}){Text("Effacer l’historique")}
 }}}
}
