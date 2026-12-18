package com.mailvori.android

import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightPalette = lightColorScheme(
    primary=Color(0xFF315AB8),onPrimary=Color.White,
    primaryContainer=Color(0xFFE5EDFC),onPrimaryContainer=Color(0xFF1D438E),
    secondary=Color(0xFF586375),onSecondary=Color.White,
    secondaryContainer=Color(0xFFE5EDFC),onSecondaryContainer=Color(0xFF1D438E),
    tertiary=Color(0xFF586375),onTertiary=Color.White,
    background=Color.White,onBackground=Color(0xFF202631),
    surface=Color.White,onSurface=Color(0xFF202631),
    surfaceVariant=Color(0xFFF0F2F5),onSurfaceVariant=Color(0xFF586375),
    surfaceContainerLowest=Color.White,surfaceContainerLow=Color(0xFFF5F6F8),
    surfaceContainer=Color(0xFFF0F2F5),surfaceContainerHigh=Color(0xFFE9EDF2),
    surfaceContainerHighest=Color(0xFFE1E6ED),
    outline=Color(0xFF788393),outlineVariant=Color(0xFFDDE2E8),
    error=Color(0xFFB32625),onError=Color.White,
    errorContainer=Color(0xFFFFDAD6),onErrorContainer=Color(0xFF410002)
)

private val DarkPalette = darkColorScheme(
    primary=Color(0xFFAFC4FF),onPrimary=Color(0xFF142650),
    primaryContainer=Color(0xFF293B60),onPrimaryContainer=Color(0xFFD9E5FF),
    secondary=Color(0xFFB5C0D1),onSecondary=Color(0xFF202631),
    secondaryContainer=Color(0xFF293B60),onSecondaryContainer=Color(0xFFD9E5FF),
    tertiary=Color(0xFFB5C0D1),onTertiary=Color(0xFF202631),
    background=Color(0xFF15181D),onBackground=Color(0xFFECF0F6),
    surface=Color(0xFF15181D),onSurface=Color(0xFFECF0F6),
    surfaceVariant=Color(0xFF222731),onSurfaceVariant=Color(0xFFB5C0D1),
    surfaceContainerLowest=Color(0xFF111419),surfaceContainerLow=Color(0xFF1B2028),
    surfaceContainer=Color(0xFF222731),surfaceContainerHigh=Color(0xFF292F39),
    surfaceContainerHighest=Color(0xFF343D4A),
    outline=Color(0xFF8995A8),outlineVariant=Color(0xFF343D4A),
    error=Color(0xFFFFB4AB),onError=Color(0xFF690005),
    errorContainer=Color(0xFF93000A),onErrorContainer=Color(0xFFFFDAD6)
)

private fun type(size:Int,line:Int,weight:FontWeight=FontWeight.Normal,tracking:Double=0.0)=
    TextStyle(fontSize=size.sp,lineHeight=line.sp,fontWeight=weight,letterSpacing=tracking.toFloat().sp)

private val MailType=Typography(
    headlineSmall=type(24,30,FontWeight.SemiBold,-.35),
    titleLarge=type(20,26,FontWeight.SemiBold,-.2),
    titleMedium=type(16,22,FontWeight.Medium),
    titleSmall=type(15,20,FontWeight.Medium),
    bodyLarge=type(16,25),
    bodyMedium=type(14,20),
    bodySmall=type(13,18),
    labelLarge=type(14,19,FontWeight.Medium),
    labelMedium=type(12,16,FontWeight.Medium),
    labelSmall=type(12,16)
)
private val MailShapes=Shapes(
    extraSmall=RoundedCornerShape(6.dp),small=RoundedCornerShape(10.dp),
    medium=RoundedCornerShape(12.dp),large=RoundedCornerShape(16.dp),
    extraLarge=RoundedCornerShape(20.dp)
)

@Composable internal fun MailvoriTheme(dark:Boolean,content:@Composable ()->Unit) {
    MaterialTheme(colorScheme=if(dark)DarkPalette else LightPalette,typography=MailType,shapes=MailShapes,content=content)
}

@Composable internal fun MailSearch(
    value:String,onChange:(String)->Unit,placeholder:String,modifier:Modifier=Modifier,
    trailing:@Composable ()->Unit={}
) {
    Surface(modifier=modifier,shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surfaceVariant) {
        Row(Modifier.fillMaxWidth().heightIn(min=48.dp).padding(start=12.dp),verticalAlignment=Alignment.CenterVertically) {
            MailGlyph("search",size=20)
            Spacer(Modifier.width(10.dp))
            BasicTextField(value,onChange,modifier=Modifier.weight(1f).padding(vertical=12.dp).semanticsFor(placeholder),
                textStyle=MaterialTheme.typography.bodyLarge.copy(color=MaterialTheme.colorScheme.onSurface),
                singleLine=true,keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
                cursorBrush=SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox={inner->Box{if(value.isEmpty())Text(placeholder,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant);inner()}})
            trailing()
        }
    }
}

@Composable internal fun MailCategory(text:String,selected:Boolean,onClick:()->Unit) {
    Box(Modifier.heightIn(min=48.dp).selectable(selected=selected,role=Role.Tab,onClick=onClick).padding(vertical=6.dp),
        contentAlignment=Alignment.Center) {
        Box(Modifier.background(if(selected)MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            MaterialTheme.shapes.small).padding(horizontal=13.dp,vertical=8.dp),contentAlignment=Alignment.Center) {
            Text(text,style=MaterialTheme.typography.labelLarge,
                color=if(selected)MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight=if(selected)FontWeight.SemiBold else FontWeight.Normal)
        }
    }
}

@Composable internal fun MailPrimaryButton(text:String,onClick:()->Unit,modifier:Modifier=Modifier,
    enabled:Boolean=true,icon:String?=null) {
    Button(onClick=onClick,modifier=modifier.heightIn(min=48.dp),enabled=enabled,
        shape=MaterialTheme.shapes.small,contentPadding=PaddingValues(horizontal=14.dp,vertical=10.dp)) {
        if(icon!=null){MailGlyph(icon,tint=LocalContentColor.current,size=20);Spacer(Modifier.width(8.dp))}
        Text(text,maxLines=1,style=MaterialTheme.typography.labelLarge)
    }
}
