"""Shared candidate service adapter. ROI coordinates are EXIF-oriented image pixel edges."""
import math
from pathlib import Path
import numpy as np
from PIL import Image,ImageOps

ORIENTATION_TAG=274
TRANSPOSE={2:Image.Transpose.FLIP_LEFT_RIGHT,3:Image.Transpose.ROTATE_180,4:Image.Transpose.FLIP_TOP_BOTTOM,5:Image.Transpose.TRANSPOSE,6:Image.Transpose.ROTATE_270,7:Image.Transpose.TRANSVERSE,8:Image.Transpose.ROTATE_90}

def oriented_size(size,orientation):
 w,h=size
 return (h,w) if orientation in (5,6,7,8) else (w,h)

def orient_box(box,raw_size,orientation):
 w,h=raw_size
 def point(x,y):
  return {1:(x,y),2:(w-x,y),3:(w-x,h-y),4:(x,h-y),5:(y,x),6:(h-y,x),7:(h-y,w-x),8:(y,w-x)}[orientation]
 x0,y0,x1,y1=box;points=[point(x,y) for x in (x0,x1) for y in (y0,y1)]
 return [min(p[0] for p in points),min(p[1] for p in points),max(p[0] for p in points),max(p[1] for p in points)]

def open_oriented(path):
 with Image.open(path) as raw:
  orientation=int(raw.getexif().get(ORIENTATION_TAG,1));size=raw.size
  if orientation not in range(1,9):raise ValueError('Unexpected EXIF orientation')
  image=ImageOps.exif_transpose(raw).convert('RGB')
 return image,dict(raw_size=list(size),oriented_size=list(image.size),exif_orientation=orientation,coordinate_space='exif_oriented_pixels')

def orient_mask(mask,orientation):return mask.transpose(TRANSPOSE[orientation]) if orientation in TRANSPOSE else mask.copy()

def plan_square(size,roi,expansion=2.,min_side=64,coordinate_size=None):
 w,h=map(int,size)
 if w<=0 or h<=0:raise ValueError('Invalid image dimensions')
 if coordinate_size is not None and tuple(coordinate_size)!=(w,h):raise ValueError('Client coordinate dimensions differ from EXIF-oriented image')
 if len(roi)!=4 or not all(math.isfinite(float(x)) for x in roi):raise ValueError('ROI must have four finite pixel coordinates')
 x0,y0,x1,y1=map(float,roi)
 if not 0<=x0<x1<=w or not 0<=y0<y1<=h:raise ValueError('ROI outside oriented image')
 if not math.isfinite(expansion) or expansion<1 or min_side<1:raise ValueError('Invalid crop expansion')
 long=max(x1-x0,y1-y0);short=min(w,h);wanted=max(min_side,math.ceil(long*expansion))
 fallback=long>short
 if fallback:box=[0,0,w,h];limited=False;shifted=False;reason='roi_longer_than_short_image_side'
 else:
  side=min(short,wanted);raw_left=round((x0+x1-side)/2);raw_top=round((y0+y1-side)/2)
  left=max(0,min(w-side,raw_left));top=max(0,min(h-side,raw_top));box=[left,top,left+side,top+side]
  limited=wanted>short;shifted=left!=raw_left or top!=raw_top;reason=None
 return dict(coordinate_space='exif_oriented_pixels',oriented_size=[w,h],user_roi=[x0,y0,x1,y1],crop_box=box,crop_size=[box[2]-box[0],box[3]-box[1]],expansion=expansion,min_native_side=min_side,full_frame_fallback=fallback,fallback_reason=reason,side_limited=limited,shifted_inside=shifted,is_square=box[2]-box[0]==box[3]-box[1],padding=False,input_size=[256,256],normalization='RGB float32/255')

def prepare_region(image,roi,expansion=2.,coordinate_size=None):
 geometry=plan_square(image.size,roi,expansion,coordinate_size=coordinate_size)
 # Caller supplies the already EXIF-oriented image (open_oriented); never transpose twice.
 crop=image.convert('RGB').crop(tuple(geometry['crop_box'])).resize((256,256),Image.Resampling.BILINEAR)
 tensor=np.asarray(crop,dtype=np.float32).transpose(2,0,1)/255.
 return tensor,geometry

def restore_heatmap(probabilities,geometry):
 array=np.asarray(probabilities,dtype=np.float32)
 if array.ndim!=2 or not array.size or not np.isfinite(array).all():raise ValueError('Expected finite2D model heatmap')
 w,h=geometry['oriented_size'];x0,y0,x1,y1=geometry['crop_box']
 if not 0<=x0<x1<=w or not 0<=y0<y1<=h:raise ValueError('Invalid crop metadata')
 resized=np.asarray(Image.fromarray(array).resize((x1-x0,y1-y0),Image.Resampling.BILINEAR),dtype=np.float32)
 result=np.full((h,w),np.nan,dtype=np.float32);result[y0:y1,x0:x1]=resized
 return result
