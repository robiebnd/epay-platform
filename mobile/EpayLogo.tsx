import React from "react";
import {Image,ImageStyle,StyleProp,StyleSheet} from "react-native";

const logo=require("./assets/Epay-Logo.png");

export default function EpayLogo({
  width=185,
  height=55,
  style
}:{
  width?:number;
  height?:number;
  style?:StyleProp<ImageStyle>
}){
  return (
    <Image
      accessibilityLabel="e-pay"
      source={logo}
      resizeMode="contain"
      style={[styles.logo,{width,height},style]}
    />
  );
}

const styles=StyleSheet.create({
  logo:{
    width:185,
    height:55
  }
});
