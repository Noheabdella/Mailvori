package com.mailvori.android

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

internal fun Modifier.semanticsFor(label:String) = semantics { contentDescription=label }

@Composable internal fun MailAction(
    icon:String, label:String, enabled:Boolean=true,
    tint:Color=MaterialTheme.colorScheme.onSurfaceVariant,
    filled:Boolean=false, onClick:()->Unit
) {
    IconButton(onClick=onClick,enabled=enabled,modifier=Modifier.size(48.dp).semanticsFor(label)) {
        MailGlyph(icon,tint=if(enabled)tint else tint.copy(alpha=.38f),filled=filled)
    }
}

// Drawn on a 24-unit grid, independent of icon-font dependencies.
@Composable internal fun MailGlyph(
    name:String, tint:Color=MaterialTheme.colorScheme.onSurfaceVariant, size:Int=22,filled:Boolean=false
) {
    Canvas(Modifier.size(size.dp)) {
        val u=this.size.minDimension/24f
        val stroke=Stroke(width=1.8f*u,cap=StrokeCap.Round,join=StrokeJoin.Round)
        fun p(x:Float,y:Float)=Offset(x*u,y*u)
        fun line(x1:Float,y1:Float,x2:Float,y2:Float)=drawLine(tint,p(x1,y1),p(x2,y2),1.8f*u,StrokeCap.Round)
        fun path(vararg xy:Float,close:Boolean=false,fill:Boolean=false){
            val shape=Path().apply{
                moveTo(xy[0]*u,xy[1]*u)
                for(i in 2 until xy.size step 2)lineTo(xy[i]*u,xy[i+1]*u)
                if(close)this.close()
            }
            if(fill)drawPath(shape,tint) else drawPath(shape,tint,style=stroke)
        }
        fun rect(x:Float,y:Float,w:Float,h:Float)=drawRect(tint,p(x,y),Size(w*u,h*u),style=stroke)
        fun circle(x:Float,y:Float,r:Float)=drawCircle(tint,r*u,p(x,y),style=stroke)
        when(name){
            "menu"->{line(4f,6f,20f,6f);line(4f,12f,17f,12f);line(4f,18f,20f,18f)}
            "back"->{path(11f,5f,4f,12f,11f,19f);line(4f,12f,21f,12f)}
            "close"->{line(6f,6f,18f,18f);line(18f,6f,6f,18f)}
            "search"->{circle(10f,10f,6f);line(14.5f,14.5f,20f,20f)}
            "filter"->{line(4f,6f,20f,6f);line(7f,12f,17f,12f);line(10f,18f,14f,18f)}
            "chevron"->path(6f,9f,12f,15f,18f,9f)
            "inbox"->{path(3f,10f,7f,4f,17f,4f,21f,10f,21f,20f,3f,20f,close=true);path(3f,12f,8f,12f,10f,15f,14f,15f,16f,12f,21f,12f)}
            "mail"->{rect(3f,5f,18f,14f);path(3f,6f,12f,13f,21f,6f)}
            "star"->{
                val xy=FloatArray(20)
                for(i in 0..9){val a=(-Math.PI/2+i*Math.PI/5);val r=if(i%2==0)9.5 else 4.3;xy[i*2]=(12+cos(a)*r).toFloat();xy[i*2+1]=(12+sin(a)*r).toFloat()}
                path(*xy,close=true,fill=filled)
            }
            "archive"->{rect(3f,4f,18f,4f);path(5f,8f,5f,20f,19f,20f,19f,8f);line(9f,12f,15f,12f)}
            "trash"->{line(3f,6f,21f,6f);path(9f,6f,9f,3f,15f,3f,15f,6f);path(5f,6f,6f,21f,18f,21f,19f,6f);line(10f,10f,10f,17f);line(14f,10f,14f,17f)}
            "send"->{path(3f,4f,22f,12f,3f,20f,7f,12f,close=true);line(7f,12f,15f,12f)}
            "edit"->{path(4f,16f,16f,4f,20f,8f,8f,20f,3f,21f,close=true);line(13f,7f,17f,11f)}
            "reply"->{path(10f,5f,3f,12f,10f,19f);path(3f,12f,15f,12f,20f,17f)}
            "forward"->{path(14f,5f,21f,12f,14f,19f);path(21f,12f,9f,12f,4f,17f)}
            "refresh"->{drawArc(tint,40f,280f,false,p(4f,4f),Size(16f*u,16f*u),style=stroke);path(16f,3f,20f,4f,20f,9f)}
            "accounts"->{circle(10f,8f,3f);path(3f,20f,3f,16f,7f,13f,13f,13f,17f,16f,17f,20f);path(16f,5f,20f,8f,17f,11f)}
            "add"->{line(12f,4f,12f,20f);line(4f,12f,20f,12f)}
            "check"->path(4f,12f,9f,17f,20f,6f)
            "tag"->{path(3f,4f,13f,4f,21f,12f,12f,21f,3f,12f,close=true);circle(8f,9f,1.2f)}
            "clip"->{path(8f,13f,14f,7f,17f,10f,10f,17f,6f,13f,15f,4f,21f,10f,10f,21f,3f,14f)}
            "settings"->{circle(12f,12f,3f);circle(12f,12f,7f);for(i in 0..7){val a=i*Math.PI/4;line((12+cos(a)*7).toFloat(),(12+sin(a)*7).toFloat(),(12+cos(a)*10).toFloat(),(12+sin(a)*10).toFloat())}}
        }
    }
}
