import React from "react";
import {StyleProp,StyleSheet,Text,TextStyle} from "react-native";

export default function EpayLogo({width=150,height=45,style}:{width?:number;height?:number;style?:StyleProp<TextStyle>}){
  const fontSize=Math.min(height*0.78,width*0.24);
  return <Text accessibilityLabel="e-pay" style={[styles.logo,{fontSize},style]}>e-pay</Text>;
}

const styles=StyleSheet.create({
  logo:{
    color:"#123B86",
    fontFamily:"GoogleSansFlex_800ExtraBold",
    letterSpacing:-1.4,
    lineHeight:45
  }
});
