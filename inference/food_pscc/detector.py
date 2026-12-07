"""Single-photo localization prototype; no automatic authenticity decision."""
from pathlib import Path
import hashlib
import numpy as np
from PIL import Image
import torch
from torch.nn import functional as F
from ._vendor.models.seg_hrnet import get_seg_model
from ._vendor.models.seg_hrnet_config import get_hrnet_cfg
from ._vendor.models.NLCDetection import NLCDetection
from ._vendor.models.detection_head import DetectionHead
from ._vendor.utils.config import get_pscc_args

DEFAULT_WEIGHTS=Path(__file__).resolve().parents[1]/'weights/food114_B3128.pt'

class FoodEditDetector:
    def __init__(self,weights=DEFAULT_WEIGHTS,device='cpu',expected_sha256=None):
        self.device=torch.device(device)
        if self.device.type=='cuda' and not torch.cuda.is_available():
            raise RuntimeError('CUDA unavailable; choose device=cpu or install the proper CUDA-enabled PyTorch')
        self.weights=Path(weights)
        if expected_sha256 is None and self.weights.resolve() == DEFAULT_WEIGHTS.resolve():
            expected_sha256 = "251aa0d0f1d7d8e334ea4a1c22560d755df336a063fc672c7c8c971020fdd690"
        self.sha256=hashlib.sha256(self.weights.read_bytes()).hexdigest()
        if expected_sha256 and self.sha256!=expected_sha256:
            raise ValueError('Checkpoint checksum mismatch')
        checkpoint=torch.load(self.weights,map_location='cpu',weights_only=True)
        if checkpoint.get('stage')!='b' or checkpoint.get('image_size')!=256:
            raise ValueError('Expected a verified stage-b 256px checkpoint')
        args=get_pscc_args();args.crop_size=[256,256]
        cfg=get_hrnet_cfg();cfg.PRETRAINED=''
        self.nets=[get_seg_model(cfg),NLCDetection(args),DetectionHead(args)]
        for name,net in zip(('HRNet','NLCDetection','DetectionHead'),self.nets):
            state={k.removeprefix('module.'):v for k,v in checkpoint['models'][name].items()}
            net.load_state_dict(state,strict=True)
            net.to(self.device).eval().requires_grad_(False)

    @torch.inference_mode()
    def predict(self,image,include_debug_score=False):
        if isinstance(image,Image.Image):
            rgb=image.convert('RGB')
        else:
            with Image.open(image) as opened:rgb=opened.convert('RGB')
        # Exactly match the experiment: decoded RGB, no EXIF rotation, no normalization.
        width,height=rgb.size
        resized=rgb.resize((256,256),Image.Resampling.BILINEAR)
        array=np.array(resized,dtype=np.uint8,copy=True)
        tensor=torch.from_numpy(array).permute(2,0,1).float().div(255).unsqueeze(0).to(self.device)
        features=self.nets[0](tensor)
        score=float(self.nets[2](features).float().softmax(1)[0,1]) if include_debug_score else None
        prob=F.interpolate(self.nets[1](features)[0].float(),(256,256),mode='bilinear',align_corners=False)[0,0].cpu().numpy()
        if not np.isfinite(prob).all() or (score is not None and not np.isfinite(score)):
            raise RuntimeError('Nonfinite inference output')
        if prob.min() < -1e-5 or prob.max() > 1+1e-5:
            raise RuntimeError('Expected sigmoid localization output')
        info={'model_id':'pscc_food114_B3128_1207','checkpoint_sha256':self.sha256,
              'prototype_only':True,'image_decision_enabled':False,
              'input_width':width,'input_height':height,'analysis_width':256,'analysis_height':256,
              'display_mask_threshold':0.5,'map_fraction_above_display_threshold':float((prob>.5).mean()),
              'map_axes':'height,width; top-left origin; x=column,y=row',
              'exif_rotation_applied':False}
        if include_debug_score:
            info['debug_image_ai_score'] = score
            info['debug_image_score_is_calibrated_probability'] = False
        return info,prob.astype(np.float32,copy=False)
