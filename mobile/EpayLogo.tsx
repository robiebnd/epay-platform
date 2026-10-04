import React from "react";
import {StyleProp,StyleSheet,ViewStyle} from "react-native";
import {Image} from "expo-image";

const logo=require("./assets/Epay-Logo.png");

export default function EpayLogo({
  width=185,
  height=55,
  style
}:{
  width?:number;
  height?:number;
  style?:StyleProp<ViewStyle>
}){
  return <Image
    accessibilityLabel="e-pay"
    source={logo}
    contentFit="contain"
    style={[styles.logo,{width,height},style]}
  />;
}

const styles=StyleSheet.create({
  logo:{alignSelf:"flex-start"}
});
